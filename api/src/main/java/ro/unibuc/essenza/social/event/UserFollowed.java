package ro.unibuc.essenza.social.event;

public record UserFollowed(long followerId, String followerName, long followeeId) {
}
