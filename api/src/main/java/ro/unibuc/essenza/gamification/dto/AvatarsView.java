package ro.unibuc.essenza.gamification.dto;

import java.util.List;

/** GET /me/avatars: the member's level, the chosen avatar (null for the initials) and every avatar. */
public record AvatarsView(int level, String current, List<AvatarView> avatars) {
}
