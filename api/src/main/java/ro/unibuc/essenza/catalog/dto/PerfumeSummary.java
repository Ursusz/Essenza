package ro.unibuc.essenza.catalog.dto;

/**
 * Short perfume card used by other modules (scan results, lists); ratingScore is the community score, null
 * until the first review, and catalogRating / catalogVotes the source catalog's (Fragrantica) rating.
 */
public record PerfumeSummary(long id, String name, String brand, String concentration, Double ratingScore,
                             Double catalogRating, Integer catalogVotes) {
}
