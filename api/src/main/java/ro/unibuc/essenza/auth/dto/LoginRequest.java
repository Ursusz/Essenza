package ro.unibuc.essenza.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Introdu adresa de e-mail.") String email,
        @NotBlank(message = "Introdu parola.") String password) {
}
