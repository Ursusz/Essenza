package ro.unibuc.essenza.support;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import ro.unibuc.essenza.scan.domain.ScanStatus;

/** Inserts scans directly, without a photo in S3 (POST /scans is covered by ScanUploadIntegrationTest). */
public final class ScanFixture {

    private final JdbcTemplate jdbc;

    public ScanFixture(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public UUID processing() {
        return processing(null);
    }

    /** A DRAFT whose photo was never uploaded. */
    public UUID draft(Long userId) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into scan (id, user_id, image_key, status, submitted_at) values (?, ?, ?, 'DRAFT', null)",
                id, userId, "drafts/" + id);
        return id;
    }

    public UUID processing(Long userId) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into scan (id, user_id, image_key, status) values (?, ?, ?, 'PROCESSING')",
                id, userId, "uploads/" + id);
        return id;
    }

    public UUID withResult(ScanStatus status, Long userId, Long matchedPerfumeId, long... candidatePerfumeIds) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into scan (id, user_id, image_key, status, top_score, matched_perfume_id)
                values (?, ?, ?, ?, 0.9, ?)
                """, id, userId, "uploads/" + id, status.name(), matchedPerfumeId);
        for (int i = 0; i < candidatePerfumeIds.length; i++) {
            jdbc.update("insert into scan_candidate (scan_id, rank, perfume_id, similarity) values (?, ?, ?, ?)",
                    id, i + 1, candidatePerfumeIds[i], 0.9 - i * 0.01);
        }
        return id;
    }

    public long member() {
        return jdbc.queryForObject("""
                insert into app_user (email, password_hash, display_name) values (?, 'x', 'Test') returning id
                """, Long.class, UUID.randomUUID() + "@example.com");
    }

    public void markTimedOut(UUID scanId) {
        jdbc.update("update scan set status = 'ERROR' where id = ?", scanId);
    }
}
