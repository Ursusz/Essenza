package ro.unibuc.essenza.gamification.dto;

public record LeaderboardEntry(int rank, long userId, String displayName, String avatar, int level, int points,
                               boolean influencer, boolean me) {
}
