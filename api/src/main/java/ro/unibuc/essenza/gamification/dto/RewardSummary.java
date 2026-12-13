package ro.unibuc.essenza.gamification.dto;

import java.util.List;

/** Shown right after an action (S05, S06, S10): XP earned, the new level, new badges and completed quests. */
public record RewardSummary(int xpAwarded, Integer level, List<String> newBadges, List<String> completedQuests) {

    public static RewardSummary none() {
        return new RewardSummary(0, null, List.of(), List.of());
    }
}
