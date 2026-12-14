package ro.unibuc.essenza.auth.dto;

import ro.unibuc.essenza.auth.domain.Role;

/** Public view of an author: no e-mail. */
public record UserCard(long id, String displayName, Role role, int xpTotal, String avatar) {

    public boolean influencer() {
        return role == Role.INFLUENCER;
    }
}
