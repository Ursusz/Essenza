package ro.unibuc.essenza.support;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Mock of the catalog ingestion job (Implementare 12, Cojoacă): writes brands, perfumes and image
 * embeddings straight into the database. Tests should use a fresh model version each, so their
 * images never meet in a search.
 */
public final class CatalogFixture {

    private final JdbcTemplate jdbc;

    public CatalogFixture(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public static String newModelVersion() {
        return "test-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public long perfume(String name) {
        Long brandId = jdbc.queryForObject(
                "insert into brand (name) values (?) returning id", Long.class, "Brand " + UUID.randomUUID());
        return jdbc.queryForObject(
                "insert into perfume (brand_id, name) values (?, ?) returning id", Long.class, brandId, name);
    }

    public void image(long perfumeId, float[] embedding, String modelVersion) {
        jdbc.update("""
                insert into perfume_image (perfume_id, image_key, embedding, model_version)
                values (?, ?, CAST(? AS vector), ?)
                """, perfumeId, "catalog/" + UUID.randomUUID(), TestVectors.toJson(embedding), modelVersion);
    }
}
