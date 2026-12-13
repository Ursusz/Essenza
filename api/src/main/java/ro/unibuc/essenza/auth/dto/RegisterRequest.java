package ro.unibuc.essenza.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Messages are shown next to the fields of the S01 form.
public record RegisterRequest(
        @NotBlank(message = "Introdu adresa de e-mail.")
        @Email(message = "Adresa de e-mail nu este validă.")
        @Size(max = 254, message = "Adresa de e-mail este prea lungă.")
        String email,
        @NotBlank(message = "Introdu o parolă.")
        @Size(min = 8, max = 72, message = "Parola trebuie să aibă între 8 și 72 de caractere.")
        String password,
        @NotBlank(message = "Introdu numele afișat.")
        @Size(min = 2, max = 50, message = "Numele afișat trebuie să aibă între 2 și 50 de caractere.")
        String displayName) {

    // Trimmed before validation: phone keyboards often append a space to the e-mail.
    public RegisterRequest {
        email = email == null ? null : email.trim();
        displayName = displayName == null ? null : displayName.trim();
    }
}
