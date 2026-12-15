package ro.unibuc.essenza.gamification.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.HashSet;
import java.util.NavigableSet;
import java.util.Set;

/**
 * Days in a row with at least one XP event. Today counts once the member did something; until then the
 * streak shown is the one that ended yesterday. One missed day per calendar week is forgiven (a "freeze"),
 * so a single busy day doesn't reset a long streak.
 *
 * @param start first day of the current streak, null when it is 0
 */
public record Streak(int current, int best, boolean activeToday, LocalDate start) {

    public static final int MAX_DAYS = 400;

    public static Streak of(NavigableSet<LocalDate> days, LocalDate today) {
        boolean activeToday = days.contains(today);
        LocalDate day = activeToday ? today : today.minusDays(1);
        int current = 0;
        LocalDate start = null;
        Set<LocalDate> frozenWeeks = new HashSet<>();
        for (int i = 0; i < MAX_DAYS; i++) {
            if (days.contains(day)) {
                current++;
                start = day;
                day = day.minusDays(1);
            } else if (days.contains(day.minusDays(1)) && frozenWeeks.add(weekOf(day))) {
                day = day.minusDays(1);
            } else {
                break;
            }
        }
        return new Streak(current, Math.max(current, best(days)), activeToday, start);
    }

    private static int best(NavigableSet<LocalDate> days) {
        int best = 0;
        int run = 0;
        LocalDate previous = null;
        Set<LocalDate> frozenWeeks = new HashSet<>();
        for (LocalDate day : days) {
            if (previous != null && previous.plusDays(1).equals(day)) {
                run++;
            } else if (previous != null && previous.plusDays(2).equals(day) && frozenWeeks.add(weekOf(previous.plusDays(1)))) {
                run++;
            } else {
                run = 1;
                frozenWeeks.clear();
            }
            best = Math.max(best, run);
            previous = day;
        }
        return best;
    }

    private static LocalDate weekOf(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
