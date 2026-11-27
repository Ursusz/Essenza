package ro.unibuc.essenza.common.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Grants ROLE_INTERNAL to /internal/** requests carrying the correct shared secret.
 * Requests without it stay anonymous and are rejected by {@link SecurityConfig}.
 */
class InternalSecretFilter extends OncePerRequestFilter {

    static final String ROLE = "INTERNAL";

    private final byte[] expectedSecret;

    InternalSecretFilter(String internalSecret) {
        this.expectedSecret = internalSecret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(request.getContextPath() + ApiPaths.INTERNAL + "/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String provided = request.getHeader(ApiPaths.INTERNAL_SECRET_HEADER);
        // Constant-time comparison, so the secret can't be guessed from response timing.
        if (provided != null
                && MessageDigest.isEqual(expectedSecret, provided.getBytes(StandardCharsets.UTF_8))) {
            var authentication = new UsernamePasswordAuthenticationToken(
                    "scan-processor", null, List.of(new SimpleGrantedAuthority("ROLE_" + ROLE)));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        chain.doFilter(request, response);
    }
}
