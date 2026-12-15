package ro.unibuc.essenza.gamification.dto;

import ro.unibuc.essenza.gamification.domain.Streak;

/** Days in a row; {@code activeToday} is false while today's action is still to do. */
public record StreakView(int current, int best, boolean activeToday) {

    public static StreakView of(Streak streak) {
        return new StreakView(streak.current(), streak.best(), streak.activeToday());
    }
}
