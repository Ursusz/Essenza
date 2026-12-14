package ro.unibuc.essenza.auth.dto;

import ro.unibuc.essenza.auth.domain.AppUser;
import ro.unibuc.essenza.auth.domain.Role;

/** The account; {@code avatar} is the chosen avatar's code, null for the initials. */
public record UserView(long id, String email, String displayName, Role role, int xpTotal, String avatar) {

    public static UserView of(AppUser user) {
        return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole(), user.getXpTotal(),
                user.getAvatarCode());
    }
}
