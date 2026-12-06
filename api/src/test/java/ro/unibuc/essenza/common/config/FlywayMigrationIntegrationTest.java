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