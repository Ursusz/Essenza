package ro.unibuc.essenza.auth.dto;

public record AuthResponse(String token, UserView user) {
}
