package ro.unibuc.essenza.gamification.dto;

import ro.unibuc.essenza.gamification.domain.Levels;
import ro.unibuc.essenza.gamification.domain.XpType;

/**
 * Where the member stands after an action: the level starts at {@code levelXp} and the next one at
 * {@code nextLevelXp}; {@code scansToNextLevel} confirmed scans close the gap, and the next level
 * unlocks {@code nextAvatar} (null when it unlocks none).
 */
public record LevelProgress(int level, int xp, int levelXp, int nextLevelXp, int scansToNextLevel,
                            String nextAvatar) {

    public static LevelProgress of(int xp, String nextAvatar) {
        int level = Levels.level(xp);
        int next = Levels.xpForLevel(level + 1);
        int perScan = XpType.SCAN_CONFIRM.points();
        return new LevelProgress(level, xp, Levels.xpForLevel(level), next, (next - xp + perScan - 1) / perScan,
                nextAvatar);
    }
}
