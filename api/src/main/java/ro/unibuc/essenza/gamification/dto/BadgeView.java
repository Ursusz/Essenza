package ro.unibuc.essenza.gamification.dto;

import java.time.Instant;

/** A badge of the catalogue; awardedAt is null while the member hasn't earned it. */
public record BadgeView(String code, String name, String description, Instant awardedAt) {
}
