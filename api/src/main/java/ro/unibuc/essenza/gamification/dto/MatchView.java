package ro.unibuc.essenza.gamification.dto;

/** How close a perfume is to the member's scent profile (0–100; null without a profile). */
public record MatchView(Integer match, boolean huntTarget) {
}
