package ro.unibuc.essenza.support;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Direct writes for gamification and community tests (roles, XP history, notes, buckets). */
public final class Community {

    private static final ZoneId BUCHAREST = ZoneId.of("Europe/Bucharest");

    private final JdbcTemplate jdbc;

    public Community(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void role(long userId, String role) {
        jdbc.update("UPDATE app_user SET role = ? WHERE id = ?", role, userId);
    }

    /** An XP event in the past, with xp_total kept in sync; the reference is unique. */
    public void xp(long userId, int points, Instant at) {
        jdbc.update("""
                INSERT INTO xp_event (user_id, type, ref_type, ref_id, points, local_day, created_at)
                VALUES (?, 'REVIEW_BASE', 'TEST', ?, ?, ?, ?)
                """, userId, Math.abs(UUID.randomUUID().getMostSignificantBits()), points,
                LocalDate.ofInstant(at, BUCHAREST), Timestamp.from(at));
        jdbc.update("UPDATE app_user SET xp_total = xp_total + ? WHERE id = ?", points, userId);
    }

    public void note(long perfumeId, String name, String layer) {
        Long noteId = jdbc.queryForObject("""
                INSERT INTO fragrance_note (name) VALUES (?)
                ON CONFLICT (name) DO UPDATE SET name = EXCLUDED.name RETURNING id
                """, Long.class, name);
        jdbc.update("INSERT INTO perfume_note (perfume_id, note_id, layer) VALUES (?, ?, ?)", perfumeId, noteId, layer);
    }

    public long perfume(String brand, String name) {
        Long brandId = jdbc.queryForObject("""
                INSERT INTO brand (name) VALUES (?) ON CONFLICT (name) DO UPDATE SET name = EXCLUDED.name RETURNING id
                """, Long.class, brand);
        return jdbc.queryForObject("INSERT INTO perfume (brand_id, name, concentration) VALUES (?, ?, 'EDP') RETURNING id",
                Long.class, brandId, name);
    }

    /** A perfume the weekly hunt and the daily guess may pick: catalog votes and a catalog photo. */
    public void popular(long perfumeId, int votes) {
        jdbc.update("UPDATE perfume SET catalog_votes = ?, catalog_rating = 4.2 WHERE id = ?", votes, perfumeId);
        jdbc.update("""
                INSERT INTO perfume_image (perfume_id, image_key, embedding, model_version)
                VALUES (?, ?, CAST(? AS vector), 'test-popular')
                """, perfumeId, "catalog/" + UUID.randomUUID(), TestVectors.toJson(TestVectors.query()));
    }
}
