package ro.unibuc.essenza.catalog.dto;

/** Best cosine similarity between a photo and any image of the perfume. */
public record PerfumeSimilarity(long perfumeId, double similarity) {
}
