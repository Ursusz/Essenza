package ro.unibuc.essenza.auth.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.dto.AuthResponse;
import ro.unibuc.essenza.auth.dto.LoginRequest;
import ro.unibuc.essenza.auth.dto.RegisterRequest;
import ro.unibuc.essenza.auth.dto.UserView;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.auth.service.CurrentUser;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final CurrentUser currentUser;

    public AuthController(AuthService authService, CurrentUser currentUser) {
        this.authService = authService;
        this.currentUser = currentUser;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Fresh account data (role, XP) for a stored session. */
    @GetMapping("/me")
    public UserView me() {
        return authService.get(currentUser.requireId());
    }
}
