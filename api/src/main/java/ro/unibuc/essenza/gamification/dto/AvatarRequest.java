package ro.unibuc.essenza.gamification.dto;

import jakarta.validation.constraints.Size;

/** PUT /me/avatar: an avatar code, or null to go back to the initials. */
public record AvatarRequest(@Size(max = 30) String code) {
}
