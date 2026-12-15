package ro.unibuc.essenza.gamification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class StreakTest {

    // A Wednesday.
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

    @Test
    void countsDaysInARowUpToToday() {
        Streak streak = Streak.of(days(0, 1, 2, 3), TODAY);
        assertThat(streak.current()).isEqualTo(4);
        assertThat(streak.activeToday()).isTrue();
        assertThat(streak.start()).isEqualTo(TODAY.minusDays(3));
    }

    @Test
    void todayStillToDoKeepsYesterdaysStreak() {
        Streak streak = Streak.of(days(1, 2), TODAY);
        assertThat(streak.current()).isEqualTo(2);
        assertThat(streak.activeToday()).isFalse();
    }

    @Test
    void oneMissedDayAWeekIsForgivenTwoAreNot() {
        assertThat(Streak.of(days(0, 1, 3, 4), TODAY).current()).isEqualTo(4);
        // From Sunday 20: the gaps on Saturday 19 and Thursday 17 are in the same week, only one is forgiven.
        LocalDate sunday = LocalDate.of(2026, 12, 20);
        TreeSet<LocalDate> days = new TreeSet<>(java.util.List.of(sunday, sunday.minusDays(2), sunday.minusDays(4)));
        assertThat(Streak.of(days, sunday).current()).isEqualTo(2);
    }

    @Test
    void bestKeepsTheLongestEarlierStreak() {
        Streak streak = Streak.of(days(0, 20, 21, 22, 23, 24), TODAY);
        assertThat(streak.current()).isEqualTo(1);
        assertThat(streak.best()).isEqualTo(5);
    }

    @Test
    void nothingDoneIsZero() {
        Streak streak = Streak.of(new TreeSet<>(), TODAY);
        assertThat(streak.current()).isZero();
        assertThat(streak.start()).isNull();
    }

    private static TreeSet<LocalDate> days(int... daysAgo) {
        TreeSet<LocalDate> days = new TreeSet<>();
        for (int d : daysAgo) {
            days.add(TODAY.minusDays(d));
        }
        return days;
    }
}
