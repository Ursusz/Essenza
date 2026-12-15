package ro.unibuc.essenza.review.dto;

import java.time.Instant;
import java.util.List;
import ro.unibuc.essenza.common.domain.ContentStatus;

/** {@code helpful}: "Utilă" votes; {@code votedByMe}: the current member voted it. */
public record ReviewView(long id, long perfumeId, ReviewAuthor author, int rating, int longevity, List<String> seasons,
                         String body, String photoUrl, ContentStatus status, Instant createdAt, int helpful,
                         boolean votedByMe) {

    public ReviewView withVotes(int helpful, boolean votedByMe) {
        return new ReviewView(id, perfumeId, author, rating, longevity, seasons, body, photoUrl, status, createdAt,
                helpful, votedByMe);
    }
}
