package ro.unibuc.essenza.auth.service;

import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Reads the member id that {@link JwtAuthenticationFilter} puts in the security context. */
@Component
public class SecurityContextCurrentUser implements CurrentUser {

    @Override
    public Optional<Long> id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Long userId) {
            return Optional.of(userId);
        }
        return Optional.empty();
    }
}
