package ro.unibuc.essenza.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import ro.unibuc.essenza.IntegrationTest;

// Context startup with ddl-auto=validate also checks that the JPA entities match the schema.
class FlywayMigrationIntegrationTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void installsPgvectorAndPgTrgm() {
        List<String> extensions = jdbc.queryForList("select extname from pg_extension", String.class);
        assertThat(extensions).contains("vector", "pg_trgm");
    }

    @Test
    void createsCatalogAndScanTables() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'", String.class);
        assertThat(tables).contains("app_user", "brand", "perfume", "fragrance_note", "perfume_note",
                "perfume_image", "scan", "scan_candidate");
    }

    @Test
    void createsVectorAndTrigramIndexes() {
        String hnsw = jdbc.queryForObject(
                "select indexdef from pg_indexes where indexname = 'perfume_image_embedding_hnsw_idx'", String.class);
        assertThat(hnsw).contains("hnsw").contains("vector_cosine_ops");

        String trigram = jdbc.queryForObject(
                "select indexdef from pg_indexes where indexname = 'perfume_name_trgm_idx'", String.class);
        assertThat(trigram).contains("gin").contains("gin_trgm_ops");
    }

    @Test
    void embeddingColumnHas1024Dimensions() {
        String type = jdbc.queryForObject("""
                select format_type(atttypid, atttypmod) from pg_attribute
                 where attrelid = 'perfume_image'::regclass and attname = 'embedding'
                """, String.class);
        assertThat(type).isEqualTo("vector(1024)");
    }

    @Test
    void rejectsUnknownScanStatus() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into scan (id, image_key, status) values (?, 'uploads/x', 'DONE')", UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsUnknownQualityIssue() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into scan (id, image_key, quality_issues) values (?, 'uploads/x', '{NOISY}')",
                UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void confirmedScanRequiresConfirmedAtAndPerfume() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into scan (id, image_key, status) values (?, 'uploads/x', 'CONFIRMED')", UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void userEmailIsUniqueIgnoringCase() {
        String email = "Ana-" + UUID.randomUUID() + "@example.com";
        jdbc.update("insert into app_user (email, password_hash, display_name) values (?, 'h', 'Ana')", email);
        assertThatThrownBy(() -> jdbc.update(
                "insert into app_user (email, password_hash, display_name) values (?, 'h', 'Ana')",
                email.toLowerCase()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsDistinctPerfumesWithTheSameBrandAndName() {
        // e.g. Amway "Quixotic" for women and for men in the catalog CSV
        Long brandId = jdbc.queryForObject(
                "insert into brand (name) values (?) returning id", Long.class, "Brand-" + UUID.randomUUID());
        jdbc.update("insert into perfume (brand_id, name, release_year) values (?, 'Quixotic', 1781)", brandId);
        jdbc.update("insert into perfume (brand_id, name) values (?, 'Quixotic')", brandId);

        assertThat(jdbc.queryForObject("select count(*) from perfume where brand_id = ?", Integer.class, brandId))
                .isEqualTo(2);
    }

    @Test
    void scanCandidateRankIsBetweenOneAndThree() {
        UUID scanId = UUID.randomUUID();
        jdbc.update("insert into scan (id, image_key) values (?, 'uploads/x')", scanId);
        Long brandId = jdbc.queryForObject(
                "insert into brand (name) values (?) returning id", Long.class, "Brand-" + UUID.randomUUID());
        Long perfumeId = jdbc.queryForObject(
                "insert into perfume (brand_id, name) values (?, 'Nr. 5') returning id", Long.class, brandId);

        assertThatThrownBy(() -> jdbc.update(
                "insert into scan_candidate (scan_id, rank, perfume_id, similarity) values (?, 4, ?, 0.7)",
                scanId, perfumeId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
