package ro.unibuc.essenza.catalog.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adds a perfume approved by an admin (from a member's request) to the catalog. The brand is
 * reused when it exists, ignoring case, so "dior" and "Dior" don't become two brands.
 * The new perfume has no catalog image yet: it is found by the manual search, and by the
 * visual recognition only after an image embedding is added by the ingest job.
 */
@Service
public class PerfumeCreationService {

    private final JdbcTemplate jdbc;

    public PerfumeCreationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public long create(String brandName, String perfumeName, String concentration) {
        long brandId = jdbc.query("SELECT id FROM brand WHERE lower(name) = lower(?) ORDER BY id LIMIT 1",
                        (rs, row) -> rs.getLong(1), brandName)
                .stream().findFirst()
                .orElseGet(() -> jdbc.queryForObject(
                        "INSERT INTO brand (name) VALUES (?) RETURNING id", Long.class, brandName));
        return jdbc.queryForObject(
                "INSERT INTO perfume (brand_id, name, concentration) VALUES (?, ?, ?) RETURNING id",
                Long.class, brandId, perfumeName, concentration);
    }
}
