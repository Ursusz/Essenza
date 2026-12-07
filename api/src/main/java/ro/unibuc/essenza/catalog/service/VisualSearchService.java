package ro.unibuc.essenza.catalog.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeSimilarity;
import ro.unibuc.essenza.catalog.dto.VisualSearchResult;
import ro.unibuc.essenza.catalog.repository.PerfumeImageSearchRepository;

/** Cosine search over the catalog images (design report, 3.2). Only images of the same model version are compared. */
@Service
public class VisualSearchService {

    private static final int CANDIDATES = 3;

    private final PerfumeImageSearchRepository repository;

    public VisualSearchService(PerfumeImageSearchRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public VisualSearchResult search(float[] embedding, String modelVersion, int neighbours) {
        String vector = toVectorLiteral(embedding);
        List<PerfumeSimilarity> candidates =
                repository.findMostSimilarPerfumes(vector, modelVersion, neighbours, CANDIDATES);

        double runnerUp;
        if (candidates.size() >= 2) {
            runnerUp = candidates.get(1).similarity();
        } else if (candidates.size() == 1) {
            // All N neighbours belong to one perfume: look further for s2, otherwise the δ test is meaningless.
            runnerUp = repository.bestSimilarityExcluding(vector, modelVersion, candidates.getFirst().perfumeId())
                    .orElse(0);
        } else {
            runnerUp = 0;
        }
        return new VisualSearchResult(candidates, runnerUp);
    }

    static String toVectorLiteral(float[] embedding) {
        StringBuilder literal = new StringBuilder(embedding.length * 10).append('[');
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) {
                literal.append(',');
            }
            literal.append(embedding[i]);
        }
        return literal.append(']').toString();
    }
}
