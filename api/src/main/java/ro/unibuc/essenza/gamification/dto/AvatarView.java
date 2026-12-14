package ro.unibuc.essenza.gamification.dto;

/** One avatar of the picker: unlocked once the member's level reaches {@code minLevel}. */
public record AvatarView(String code, String name, int minLevel, boolean unlocked) {
}
