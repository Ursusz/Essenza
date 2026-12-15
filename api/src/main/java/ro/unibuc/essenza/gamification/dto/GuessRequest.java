package ro.unibuc.essenza.gamification.dto;

import jakarta.validation.constraints.NotNull;

public record GuessRequest(@NotNull(message = "Alege un parfum.") Long perfumeId) {
}
