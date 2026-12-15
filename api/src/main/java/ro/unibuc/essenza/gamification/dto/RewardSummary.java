package ro.unibuc.essenza.gamification.dto;

import java.util.List;

/**
 * Shown right after an action (S05, S06, S10): XP earned, the new level, new badges, completed quests,
 * the avatars unlocked by a level-up and the progress towards the next level (null when nothing was earned).
 */
public record RewardSummary(int xpAwarded, Integer level, List<String> newBadges, List<String> completedQuests,
                            List<String> unlockedAvatars, LevelProgress progress, List<String> highlights,
                            Integer streak) {

    public static RewardSummary none() {
        return new RewardSummary(0, null, List.of(), List.of(), List.of(), null, List.of(), null);
    }
}
