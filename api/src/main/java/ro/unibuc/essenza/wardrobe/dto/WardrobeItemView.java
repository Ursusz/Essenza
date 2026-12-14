package ro.unibuc.essenza.wardrobe.dto;

import java.time.Instant;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.wardrobe.domain.WardrobeStatus;

public record WardrobeItemView(PerfumeSummary perfume, WardrobeStatus status, Instant addedAt) {
}
