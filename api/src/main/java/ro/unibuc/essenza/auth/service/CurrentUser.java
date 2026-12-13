package ro.unibuc.essenza.auth.service;

import java.util.Optional;
import org.springframework.http.HttpStatus;
import ro.unibuc.essenza.common.exception.ApiException;

public interface CurrentUser {

    /** The authenticated member's id, or empty for a visitor. */
    Optional<Long> id();

    /** For member-only operations; the security rules normally reject visitors before this. */
    default long requireId() {
        return id().orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "Trebuie să te autentifici."));
    }
}
