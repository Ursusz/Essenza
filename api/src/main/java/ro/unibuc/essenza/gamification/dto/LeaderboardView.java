package ro.unibuc.essenza.gamification.dto;

import java.util.List;

/** The first 50 users; {@code me} is the current member's row, also when outside the first 50. */
public record LeaderboardView(LeaderboardPeriod period, List<LeaderboardEntry> entries, LeaderboardEntry me) {
}
