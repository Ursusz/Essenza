package ro.unibuc.essenza.gamification.dto;

import java.time.Instant;

public record QuestView(String code, String title, String period, int target, int progress, int rewardXp,
                        Instant completedAt) {
}
