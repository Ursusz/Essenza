package ro.unibuc.essenza.request.dto;

import jakarta.validation.constraints.Size;

/** The admin may correct the member's spelling before the perfume enters the catalog; blank fields keep it. */
public record ApproveRequest(
        @Size(max = 100) String brand,
        @Size(max = 200) String name,
        @Size(max = 30) String concentration,
        @Size(max = 1000) String comment) {
}
