package ro.unibuc.essenza.catalog.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;

@Repository
public class PerfumeSummaryRepository {

    private final JdbcTemplate jdbc;

    public PerfumeSummaryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<PerfumeSummary> findByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT p.id, p.name, b.name AS brand, p.concentration, p.rating_score, p.catalog_rating,
                       p.catalog_votes
                  FROM perfume p
                  JOIN brand b ON b.id = p.brand_id
                 WHERE p.id = ANY (?)
                """, ps -> ps.setArray(1, ps.getConnection().createArrayOf("bigint", ids.toArray())),
                PerfumeSummaryRepository::map);
    }

    private static PerfumeSummary map(ResultSet rs, int row) throws SQLException {
        return new PerfumeSummary(rs.getLong("id"), rs.getString("name"), rs.getString("brand"),
                rs.getString("concentration"), rs.getObject("rating_score", Double.class),
                rs.getObject("catalog_rating", Double.class), rs.getObject("catalog_votes", Integer.class));
    }
}
