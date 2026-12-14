package ro.unibuc.essenza.gamification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LevelsTest {

    @Test
    void thresholdsFollowTheDesignFormula() {
        assertThat(Levels.xpForLevel(1)).isZero();
        assertThat(Levels.xpForLevel(2)).isEqualTo(100);
        assertThat(Levels.xpForLevel(5)).isEqualTo(1000);
    }

    @Test
    void levelComesStraightFromXp() {
        assertThat(Levels.level(0)).isEqualTo(1);
        assertThat(Levels.level(99)).isEqualTo(1);
        assertThat(Levels.level(100)).isEqualTo(2);
        assertThat(Levels.level(299)).isEqualTo(2);
        assertThat(Levels.level(300)).isEqualTo(3);
        assertThat(Levels.level(720)).isEqualTo(4);
        assertThat(Levels.level(1000)).isEqualTo(5);
    }
}
