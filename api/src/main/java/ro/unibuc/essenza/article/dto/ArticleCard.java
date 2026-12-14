package ro.unibuc.essenza.article.dto;

import java.time.Instant;
import ro.unibuc.essenza.article.domain.ArticleKind;
import ro.unibuc.essenza.catalog.domain.Season;

/** S14 Articole: one row of the list. */
public record ArticleCard(long id, ArticleKind kind, Season season, String title, String excerpt, ArticleAuthor author,
                          int perfumeCount, Instant createdAt) {
}
