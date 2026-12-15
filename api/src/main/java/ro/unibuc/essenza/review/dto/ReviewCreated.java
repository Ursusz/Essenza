package ro.unibuc.essenza.review.dto;

import java.util.List;
import ro.unibuc.essenza.gamification.dto.LevelProgress;

/** 201 of POST /perfumes/{id}/reviews (design report, 8.3). */
public record ReviewCreated(ReviewView review, int xpAwarded, Integer level, List<String> newBadges,
                            List<String> completedQuests, List<String> unlockedAvatars, LevelProgress progress,
                            List<String> highlights, Integer streak) {
}
