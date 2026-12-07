package ro.unibuc.essenza.catalog.dto;

import java.util.List;

/**
 * @param candidates          up to three perfumes, best first
 * @param runnerUpSimilarity  s2: the second perfume's score, 0 only if the catalog has no other perfume
 */
public record VisualSearchResult(List<PerfumeSimilarity> candidates, double runnerUpSimilarity) {

    public double topSimilarity() {
        return candidates.isEmpty() ? 0 : candidates.getFirst().similarity();
    }
}
