package ro.unibuc.essenza.catalog.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.unibuc.essenza.catalog.dto.PerfumeDetail;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;

@Repository
public class PerfumeCatalogRepository {

    private static final TypeReference<Map<String, Double>> SHARE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public PerfumeCatalogRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public Optional<PerfumeDetail> findDetail(long id) {
        List<String> top = new ArrayList<>();
        List<String> middle = new ArrayList<>();
        List<String> base = new ArrayList<>();
        jdbc.query("""
                SELECT n.name, pn.layer FROM perfume_note pn JOIN fragrance_note n ON n.id = pn.note_id
                 WHERE pn.perfume_id = ? ORDER BY n.id
                """, rs -> {
            switch (rs.getString(2)) {
                case "TOP" -> top.add(rs.getString(1));
                case "MIDDLE" -> middle.add(rs.getString(1));
                default -> base.add(rs.getString(1));
            }
        }, id);
        PerfumeDetail.Notes notes = new PerfumeDetail.Notes(top, middle, base);
        return jdbc.query("""
                SELECT p.id, p.name, b.name AS brand, p.concentration, p.rating_score, p.catalog_rating,
                       p.catalog_votes, p.release_year, p.description, p.rating_count, p.longevity_avg,
                       p.season_share::text AS season_share
                  FROM perfume p JOIN brand b ON b.id = p.brand_id
                 WHERE p.id = ?
                """, (rs, row) -> new PerfumeDetail(rs.getLong("id"), rs.getString("name"), rs.getString("brand"),
                rs.getString("concentration"), nullableDouble(rs, "rating_score"), nullableDouble(rs, "catalog_rating"),
                nullableInt(rs, "catalog_votes"), nullableInt(rs, "release_year"), rs.getString("description"), rs.getInt("rating_count"), nullableDouble(rs, "longevity_avg"),
                seasonShare(rs.getString("season_share")), notes), id).stream().findFirst();
    }

    /**
     * Manual search (F-G02, design report 8.5): trigram word similarity against "brand name", so
     * "sauvage", "dior sauvage" and small typos all match; then the most reviewed first (in Essenza, then
     * in the source catalog).
     */
    public List<PerfumeSummary> search(String query, int limit) {
        String pattern = "%" + query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return jdbc.query("""
                SELECT p.id, p.name, b.name AS brand, p.concentration, p.rating_score, p.catalog_rating,
                       p.catalog_votes
                  FROM perfume p
                  JOIN brand b ON b.id = p.brand_id
                  CROSS JOIN LATERAL (SELECT b.name || ' ' || p.name AS full_name) f
                 WHERE p.status = 'APPROVED'
                   AND (word_similarity(?, f.full_name) >= 0.45 OR f.full_name ILIKE ?)
                 ORDER BY word_similarity(?, f.full_name) DESC, similarity(p.name, ?) DESC, p.rating_count DESC,
                          p.catalog_votes DESC NULLS LAST, p.id
                 LIMIT ?
                """, (rs, row) -> new PerfumeSummary(rs.getLong("id"), rs.getString("name"), rs.getString("brand"),
                rs.getString("concentration"), nullableDouble(rs, "rating_score"),
                nullableDouble(rs, "catalog_rating"), nullableInt(rs, "catalog_votes")),
                query, pattern, query, query, limit);
    }

    public Optional<String> catalogImageKey(long perfumeId) {
        return jdbc.queryForList("""
                SELECT image_key FROM perfume_image WHERE perfume_id = ? AND source = 'CATALOG' ORDER BY id LIMIT 1
                """, String.class, perfumeId).stream().findFirst();
    }

    private Map<String, Double> seasonShare(String value) {
        try {
            return value == null ? Map.of() : json.readValue(value, SHARE);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static Double nullableDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
