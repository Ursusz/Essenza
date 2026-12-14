package ro.unibuc.essenza.catalog.dto;

import java.util.List;
import java.util.Map;

/** S05 Fișa parfumului (F-G03): community aggregates are read from perfume, without aggregation (3.3). */
public record PerfumeDetail(long id, String name, String brand, String concentration, Double ratingScore,
                            Double catalogRating, Integer catalogVotes, Integer releaseYear, String description,
                            int ratingCount, Double longevityAvg, Map<String, Double> seasonShare, Notes notes) {

    public record Notes(List<String> top, List<String> middle, List<String> base) {
    }
}
