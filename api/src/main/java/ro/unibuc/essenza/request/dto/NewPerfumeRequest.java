package ro.unibuc.essenza.request.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** @param scanId the unrecognized scan the request comes from, if any */
public record NewPerfumeRequest(
        UUID scanId,
        @NotBlank(message = "Introdu brandul.") @Size(max = 100, message = "Brandul este prea lung.")
        String brand,
        @NotBlank(message = "Introdu numele parfumului.") @Size(max = 200, message = "Numele este prea lung.")
        String name,
        @Size(max = 30, message = "Concentrația este prea lungă.")
        String concentration,
        @Size(max = 1000, message = "Detaliile pot avea cel mult 1000 de caractere.")
        String note) {
}
