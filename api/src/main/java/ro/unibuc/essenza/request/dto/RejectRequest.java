package ro.unibuc.essenza.request.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The reason is shown to the member, so it is required. */
public record RejectRequest(
        @NotBlank(message = "Scrie motivul respingerii.") @Size(max = 1000) String comment) {
}
