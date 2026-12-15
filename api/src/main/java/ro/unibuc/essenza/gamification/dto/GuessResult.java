package ro.unibuc.essenza.gamification.dto;

import ro.unibuc.essenza.catalog.dto.PerfumeSummary;

public record GuessResult(boolean correct, PerfumeSummary answer, RewardSummary rewards) {
}
