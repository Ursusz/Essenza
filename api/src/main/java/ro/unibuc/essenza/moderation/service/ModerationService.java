package ro.unibuc.essenza.moderation.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.article.dto.ArticleCard;
import ro.unibuc.essenza.article.service.ArticleService;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeLookupService;
import ro.unibuc.essenza.common.domain.ContentStatus;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.moderation.domain.ReportTarget;
import ro.unibuc.essenza.moderation.dto.ModerationItem;
import ro.unibuc.essenza.moderation.event.ContentReported;
import ro.unibuc.essenza.moderation.event.ReportsResolved;
import ro.unibuc.essenza.moderation.repository.ContentReportRepository;
import ro.unibuc.essenza.moderation.repository.ContentReportRepository.OpenReports;
import ro.unibuc.essenza.review.dto.ReviewView;
import ro.unibuc.essenza.review.service.ReviewService;

/**
 * Moderation of reviews and articles (F-A01, F-A02): members report, an admin hides the content
 * (it keeps the row, with the HIDDEN status) or dismisses the reports; hidden content can be restored.
 * Reports and answers are published as events, for the notifications.
 */
@Service
public class ModerationService {

    private static final int QUEUE_SIZE = 100;

    private final ContentReportRepository reports;
    private final ReviewService reviews;
    private final ArticleService articles;
    private final PerfumeLookupService perfumes;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ModerationService(ContentReportRepository reports, ReviewService reviews, ArticleService articles,
                             PerfumeLookupService perfumes, ApplicationEventPublisher events, Clock clock) {
        this.reports = reports;
        this.reviews = reviews;
        this.articles = articles;
        this.perfumes = perfumes;
        this.events = events;
        this.clock = clock;
    }

    /** What a report is about, worded for the notifications. */
    private record Content(String label, String link, String linkWhenHidden, boolean visible) {
    }

    @Transactional
    public void report(long reporterId, ReportTarget target, long targetId, String reason) {
        Content content = content(target, targetId).filter(Content::visible)
                .orElseThrow(() -> new NotFoundException(target == ReportTarget.REVIEW ? "Recenzia" : "Articolul",
                        targetId));
        reports.report(reporterId, target, targetId, reason, clock.instant());
        events.publishEvent(new ContentReported(reporterId, target, targetId, content.label(), content.link(), reason,
                reports.openCount(target, targetId)));
    }

    @Transactional(readOnly = true)
    public List<ModerationItem> queue() {
        List<OpenReports> open = reports.open(QUEUE_SIZE);
        Map<Long, ReviewView> reviewViews = reviews.views(ids(open, ReportTarget.REVIEW));
        Map<Long, ArticleCard> articleCards = articles.cards(ids(open, ReportTarget.ARTICLE));
        Map<Long, PerfumeSummary> perfumeCards = perfumes.summaries(
                reviewViews.values().stream().map(ReviewView::perfumeId).distinct().toList());
        List<ModerationItem> items = new ArrayList<>();
        for (OpenReports o : open) {
            if (o.target() == ReportTarget.REVIEW && reviewViews.containsKey(o.targetId())) {
                ReviewView review = reviewViews.get(o.targetId());
                items.add(new ModerationItem(o.target(), o.targetId(), o.count(), o.reasons(), o.last(), review,
                        perfumeCards.get(review.perfumeId()), null, review.status() == ContentStatus.HIDDEN));
            } else if (o.target() == ReportTarget.ARTICLE && articleCards.containsKey(o.targetId())) {
                items.add(new ModerationItem(o.target(), o.targetId(), o.count(), o.reasons(), o.last(), null, null,
                        articleCards.get(o.targetId()), false));
            }
        }
        return items;
    }

    @Transactional(readOnly = true)
    public List<ModerationItem> hidden() {
        List<ReviewView> hiddenReviews = reviews.hidden();
        Map<Long, PerfumeSummary> perfumeCards = perfumes.summaries(
                hiddenReviews.stream().map(ReviewView::perfumeId).distinct().toList());
        List<ModerationItem> items = new ArrayList<>();
        hiddenReviews.forEach(r -> items.add(new ModerationItem(ReportTarget.REVIEW, r.id(), 0, List.of(), null, r,
                perfumeCards.get(r.perfumeId()), null, true)));
        articles.hidden().forEach(a -> items.add(new ModerationItem(ReportTarget.ARTICLE, a.id(), 0, List.of(), null,
                null, null, a, true)));
        return items;
    }

    @Transactional
    public void hide(ReportTarget target, long targetId, String comment) {
        setStatus(target, targetId, ContentStatus.HIDDEN);
        resolve(target, targetId, true, comment);
    }

    @Transactional
    public void restore(ReportTarget target, long targetId) {
        setStatus(target, targetId, ContentStatus.VISIBLE);
    }

    @Transactional
    public void dismiss(ReportTarget target, long targetId, String comment) {
        resolve(target, targetId, false, comment);
    }

    private void resolve(ReportTarget target, long targetId, boolean hidden, String comment) {
        List<Long> reporters = reports.resolve(target, targetId, clock.instant());
        content(target, targetId).ifPresent(c -> events.publishEvent(new ReportsResolved(target, targetId, c.label(),
                hidden ? c.linkWhenHidden() : c.link(), hidden, comment, reporters)));
    }

    private Optional<Content> content(ReportTarget target, long targetId) {
        return switch (target) {
            case REVIEW -> Optional.ofNullable(reviews.views(Set.of(targetId)).get(targetId)).map(review -> {
                PerfumeSummary perfume = perfumes.summaries(List.of(review.perfumeId())).get(review.perfumeId());
                String about = perfume == null ? "" : " despre " + perfume.brand() + " " + perfume.name();
                return new Content("recenzia lui " + review.author().displayName() + about,
                        "/perfumes/" + review.perfumeId() + "/reviews", "/perfumes/" + review.perfumeId(),
                        review.status() == ContentStatus.VISIBLE);
            });
            case ARTICLE -> Optional.ofNullable(articles.cards(Set.of(targetId)).get(targetId)).map(article ->
                    new Content("articolul „" + article.title() + "” scris de " + article.author().displayName(),
                            "/articles/" + targetId, "/articles", articles.visible(targetId)));
        };
    }

    private void setStatus(ReportTarget target, long targetId, ContentStatus status) {
        switch (target) {
            case REVIEW -> reviews.moderate(targetId, status);
            case ARTICLE -> articles.moderate(targetId, status);
        }
    }

    private static List<Long> ids(List<OpenReports> open, ReportTarget target) {
        return open.stream().filter(o -> o.target() == target).map(OpenReports::targetId).toList();
    }
}
