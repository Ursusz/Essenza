package ro.unibuc.essenza.review.dto;

public record VoteView(long reviewId, int helpful, boolean voted) {
}
