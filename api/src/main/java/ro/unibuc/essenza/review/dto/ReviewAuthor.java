package ro.unibuc.essenza.review.dto;

/** The influencer flag is read from the author's current role when the list is served (F-I01). */
public record ReviewAuthor(long id, String displayName, Integer level, boolean influencer, String avatar) {
}
