package ro.unibuc.essenza.moderation.dto;

import java.time.Instant;
import java.util.List;
import ro.unibuc.essenza.article.dto.ArticleCard;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.moderation.domain.ReportTarget;
import ro.unibuc.essenza.review.dto.ReviewView;

/** A reported or hidden review or article, with what the admin needs to decide. */
public record ModerationItem(ReportTarget targetType, long targetId, int reports, List<String> reasons,
                             Instant lastReportedAt, ReviewView review, PerfumeSummary perfume, ArticleCard article,
                             boolean hidden) {
}
