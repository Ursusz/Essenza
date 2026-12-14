package ro.unibuc.essenza.gamification.domain;

/**
 * Level from total XP, with the thresholds counted in confirmed scans (5 XP each): level 2 after 1 scan,
 * 3 after 5, 4 after 10, 5 after 20, 6 after 30 and so on up to level 12 after 120 scans (600 XP); past
 * the table each level needs 25 scans more. Reviews and the other actions earn XP too, so they count
 * towards the same thresholds. Replaces the design report's 50 * L * (L - 1) (3.5, step 9), so the levels
 * and the avatars they unlock come sooner.
 */
public final class Levels {

    /** Confirmed scans needed for each level, from level 1. */
    private static final int[] SCANS = {0, 1, 5, 10, 20, 30, 40, 50, 65, 80, 100, 120};
    private static final int SCANS_PER_LEVEL_AFTER = 25;
    private static final int XP_PER_SCAN = XpType.SCAN_CONFIRM.points();

    private Levels() {
    }

    public static int level(int xp) {
        int safe = Math.max(0, xp);
        for (int level = 1; level < SCANS.length; level++) {
            if (safe < xpForLevel(level + 1)) {
                return level;
            }
        }
        long top = (long) SCANS[SCANS.length - 1] * XP_PER_SCAN;
        return SCANS.length + (int) ((safe - top) / ((long) SCANS_PER_LEVEL_AFTER * XP_PER_SCAN));
    }

    public static int xpForLevel(int level) {
        if (level <= 1) {
            return 0;
        }
        long scans = level <= SCANS.length ? SCANS[level - 1]
                : SCANS[SCANS.length - 1] + (long) (level - SCANS.length) * SCANS_PER_LEVEL_AFTER;
        return (int) Math.min(Integer.MAX_VALUE, scans * XP_PER_SCAN);
    }
}
