package ro.unibuc.essenza.moderation.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import ro.unibuc.essenza.moderation.repository.ContentReportRepository;
import ro.unibuc.essenza.moderation.repository.ContentReportRepository.OpenReports;
import ro.unibuc.essenza.review.dto.ReviewView;
import ro.unibuc.essenza.review.service.ReviewService;

/**
 * Moderation of reviews and articles (F-A01, F-A02): members report, an admin hides the content
 * (it keeps the row, with the HIDDEN status) or dismisses the reports; hidden content can be restored.
 */
@Service
public class ModerationService {

    private static final int QUEUE_SIZE = 100;

    private final ContentReportRepository reports;
    private final ReviewService reviews;
    private final ArticleService articles;
    private final PerfumeLookupService perfumes;
    private final Clock clock;

    public ModerationService(ContentReportRepository reports, ReviewService reviews, ArticleService articles,
                             PerfumeLookupService perfumes, Clock clock) {
        this.reports = reports;
        this.reviews = reviews;
        this.articles = articles;
        this.perfumes = perfumes;
        this.clock = clock;
    }

    @Transactional
    public void report(long reporterId, ReportTarget target, long targetId, String reason) {
        boolean visible = switch (target) {
            case REVIEW -> reviews.views(Set.of(targetId)).values().stream()
                    .anyMatch(r -> r.status() == ContentStatus.VISIBLE);
            case ARTICLE -> articles.visible(targetId);
        };
        if (!visible) {
            throw new NotFoundException(target == ReportTarget.REVIEW ? "Recenzia" : "Articolul", targetId);
        }
        reports.report(reporterId, target, targetId, reason, clock.instant());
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
    public void hide(ReportTarget target, long targetId) {
        setStatus(target, targetId, ContentStatus.HIDDEN);
        reports.resolve(target, targetId, clock.instant());
    }

    @Transactional
    public void restore(ReportTarget target, long targetId) {
        setStatus(target, targetId, ContentStatus.VISIBLE);
    }

    @Transactional
    public void dismiss(ReportTarget target, long targetId) {
        reports.resolve(target, targetId, clock.instant());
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
