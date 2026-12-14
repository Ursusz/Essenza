package ro.unibuc.essenza.gamification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class LevelsTest {

    @Test
    void thresholdsCountConfirmedScansOfFiveXp() {
        int[] scans = IntStream.rangeClosed(1, 12).map(level -> Levels.xpForLevel(level) / 5).toArray();
        assertThat(scans).containsExactly(0, 1, 5, 10, 20, 30, 40, 50, 65, 80, 100, 120);
    }

    @Test
    void pastLevelTwelveEachLevelNeedsTwentyFiveScansMore() {
        assertThat(Levels.xpForLevel(13)).isEqualTo(725);
        assertThat(Levels.xpForLevel(14)).isEqualTo(850);
    }

    @Test
    void levelComesStraightFromXp() {
        assertThat(Levels.level(-3)).isEqualTo(1);
        assertThat(Levels.level(0)).isEqualTo(1);
        assertThat(Levels.level(4)).isEqualTo(1);
        assertThat(Levels.level(5)).isEqualTo(2);
        assertThat(Levels.level(24)).isEqualTo(2);
        assertThat(Levels.level(25)).isEqualTo(3);
        assertThat(Levels.level(125)).isEqualTo(5);
        assertThat(Levels.level(599)).isEqualTo(11);
        assertThat(Levels.level(600)).isEqualTo(12);
        assertThat(Levels.level(724)).isEqualTo(12);
        assertThat(Levels.level(725)).isEqualTo(13);
    }

    @Test
    void levelMatchesEveryThresholdExactly() {
        for (int level = 1; level < 2000; level++) {
            assertThat(Levels.level(Levels.xpForLevel(level))).isEqualTo(level);
            assertThat(Levels.level(Levels.xpForLevel(level + 1) - 1)).isEqualTo(level);
        }
        assertThat(Levels.level(Integer.MAX_VALUE)).isPositive();
    }
}
