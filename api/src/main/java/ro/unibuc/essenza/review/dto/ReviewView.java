package ro.unibuc.essenza.review.dto;

import java.time.Instant;
import java.util.List;
import ro.unibuc.essenza.common.domain.ContentStatus;

public record ReviewView(long id, long perfumeId, ReviewAuthor author, int rating, int longevity, List<String> seasons,
                         String body, String photoUrl, ContentStatus status, Instant createdAt) {
}
