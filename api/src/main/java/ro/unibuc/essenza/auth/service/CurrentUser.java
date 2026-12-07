package ro.unibuc.essenza.auth.service;

import java.util.Optional;

public interface CurrentUser {

    /** The authenticated member's id, or empty for a visitor. */
    Optional<Long> id();
}
