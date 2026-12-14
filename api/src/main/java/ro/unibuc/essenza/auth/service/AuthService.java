package ro.unibuc.essenza.auth.service;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.auth.domain.AppUser;
import ro.unibuc.essenza.auth.domain.Role;
import ro.unibuc.essenza.auth.dto.AuthResponse;
import ro.unibuc.essenza.auth.dto.LoginRequest;
import ro.unibuc.essenza.auth.dto.RegisterRequest;
import ro.unibuc.essenza.auth.dto.UserCard;
import ro.unibuc.essenza.auth.dto.UserView;
import ro.unibuc.essenza.auth.repository.AppUserRepository;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AdminProperties admins;
    private final Clock clock;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                       AdminProperties admins, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.admins = admins;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.findByEmail(email).isPresent()) {
            throw emailTaken();
        }
        Role role = admins.isAdmin(email) ? Role.ADMIN : Role.MEMBER;
        AppUser user = new AppUser(email, passwordEncoder.encode(request.password()),
                request.displayName().trim(), role, clock.instant());
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException concurrentRegistration) {
            throw emailTaken();
        }
        return new AuthResponse(jwtService.issue(user.getId()), UserView.of(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        AppUser user = users.findByEmail(normalize(request.email()))
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                        "E-mailul sau parola nu sunt corecte."));
        return new AuthResponse(jwtService.issue(user.getId()), UserView.of(user));
    }

    @Transactional(readOnly = true)
    public UserView get(long userId) {
        return users.findById(userId).map(UserView::of).orElseThrow(() -> new NotFoundException("Utilizatorul", userId));
    }

    /** Display names for other modules, so they don't read app_user themselves (design report, 7.3). */
    @Transactional(readOnly = true)
    public Map<Long, String> displayNames(Collection<Long> userIds) {
        return users.findAllById(userIds).stream()
                .collect(Collectors.toMap(AppUser::getId, AppUser::getDisplayName));
    }

    /** Authors of reviews and articles, with their current role and XP (design report, F-I01). */
    @Transactional(readOnly = true)
    public Map<Long, UserCard> cards(Collection<Long> userIds) {
        return users.findAllById(userIds).stream().collect(Collectors.toMap(AppUser::getId,
                u -> new UserCard(u.getId(), u.getDisplayName(), u.getRole(), u.getXpTotal(), u.getAvatarCode())));
    }

    /** Recipients of the admin notifications. */
    @Transactional(readOnly = true)
    public List<Long> adminIds() {
        return users.findIdsByRole(Role.ADMIN);
    }

    @Transactional(readOnly = true)
    public Role role(long userId) {
        return users.findById(userId).map(AppUser::getRole).orElseThrow(() -> new NotFoundException("Utilizatorul", userId));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException emailTaken() {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Există deja un cont cu acest e-mail.");
    }
}
