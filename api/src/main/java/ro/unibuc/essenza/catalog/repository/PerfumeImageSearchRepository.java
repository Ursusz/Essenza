package ro.unibuc.essenza.catalog.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.OptionalDouble;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.unibuc.essenza.catalog.dto.PerfumeSimilarity;

@Repository
public class PerfumeImageSearchRepository {

    private final JdbcTemplate jdbc;

    public PerfumeImageSearchRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Takes the {@code neighbours} nearest images, keeps the best one per perfume, returns the top {@code limit}. */
    public List<PerfumeSimilarity> findMostSimilarPerfumes(String vector, String modelVersion,
                                                           int neighbours, int limit) {
        enableFilteredIndexScan();
        return jdbc.query("""
                WITH nearest AS MATERIALIZED (
                    SELECT perfume_id, embedding <=> CAST(? AS vector) AS distance
                      FROM perfume_image
                     WHERE model_version = ?
                     ORDER BY distance
                     LIMIT ?)
                SELECT perfume_id, 1 - min(distance) AS similarity
                  FROM nearest
                 GROUP BY perfume_id
                 ORDER BY similarity DESC, perfume_id
                 LIMIT ?
                """, PerfumeImageSearchRepository::mapSimilarity, vector, modelVersion, neighbours, limit);
    }

    public OptionalDouble bestSimilarityExcluding(String vector, String modelVersion, long excludedPerfumeId) {
        enableFilteredIndexScan();
        List<PerfumeSimilarity> best = jdbc.query("""
                SELECT perfume_id, 1 - (embedding <=> CAST(? AS vector)) AS similarity
                  FROM perfume_image
                 WHERE model_version = ? AND perfume_id <> ?
                 ORDER BY embedding <=> CAST(? AS vector)
                 LIMIT 1
                """, PerfumeImageSearchRepository::mapSimilarity, vector, modelVersion, excludedPerfumeId, vector);
        return best.isEmpty() ? OptionalDouble.empty() : OptionalDouble.of(best.getFirst().similarity());
    }

    // Without this, HNSW returns only the ef_search nearest rows *before* the model_version filter,
    // so images of other model versions could hide the matching ones. Scoped to the current transaction.
    private void enableFilteredIndexScan() {
        jdbc.execute("SET LOCAL hnsw.iterative_scan = strict_order");
    }

    private static PerfumeSimilarity mapSimilarity(ResultSet rs, int row) throws SQLException {
        // Float rounding can push 1 - distance slightly outside [-1, 1].
        double similarity = Math.max(-1, Math.min(1, rs.getDouble("similarity")));
        return new PerfumeSimilarity(rs.getLong("perfume_id"), similarity);
    }
}
