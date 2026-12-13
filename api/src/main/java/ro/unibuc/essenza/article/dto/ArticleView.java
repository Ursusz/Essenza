package ro.unibuc.essenza.article.dto;

import java.time.Instant;
import java.util.List;
import ro.unibuc.essenza.article.domain.ArticleKind;
import ro.unibuc.essenza.catalog.domain.Season;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.common.domain.ContentStatus;

/** S15 Articol; {@code mine} lets the author edit or delete it. */
public record ArticleView(long id, ArticleKind kind, Season season, String title, String body, ArticleAuthor author,
                          List<PerfumeSummary> perfumes, ContentStatus status, Instant createdAt, Instant updatedAt,
                          boolean mine) {
}
