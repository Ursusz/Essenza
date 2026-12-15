package ro.unibuc.essenza.gamification.dto;

/** What S02 Acasă shows a member at a glance: the streak, today's guess and this week's hunt. */
public record TodayView(StreakView streak, boolean guessPlayed, int huntFound, int huntTotal) {
}
