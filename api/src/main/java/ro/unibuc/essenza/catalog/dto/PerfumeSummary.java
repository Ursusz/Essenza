package ro.unibuc.essenza.catalog.dto;

/** Short perfume card used by other modules (scan results, lists); ratingScore is null until the first review. */
public record PerfumeSummary(long id, String name, String brand, String concentration, Double ratingScore) {
}
