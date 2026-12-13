package ro.unibuc.essenza.auth.dto;

import ro.unibuc.essenza.auth.domain.AppUser;
import ro.unibuc.essenza.auth.domain.Role;

public record UserView(long id, String email, String displayName, Role role, int xpTotal) {

    public static UserView of(AppUser user) {
        return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole(), user.getXpTotal());
    }
}
