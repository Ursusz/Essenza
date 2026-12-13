package ro.unibuc.essenza.gamification.domain;

/** Level from total XP (design report 3.5, step 9): XP_needed(L) = 50 * L * (L - 1). */
public final class Levels {

    private Levels() {
    }

    public static int level(int xp) {
        return (int) Math.floor((1 + Math.sqrt(1 + Math.max(0, xp) / 12.5)) / 2);
    }

    public static int xpForLevel(int level) {
        return 50 * level * (level - 1);
    }
}
