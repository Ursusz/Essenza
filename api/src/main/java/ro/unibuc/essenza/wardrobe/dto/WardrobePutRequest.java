package ro.unibuc.essenza.wardrobe.dto;

import jakarta.validation.constraints.NotNull;
import ro.unibuc.essenza.wardrobe.domain.WardrobeStatus;

public record WardrobePutRequest(@NotNull(message = "Alege categoria.") WardrobeStatus status) {
}
