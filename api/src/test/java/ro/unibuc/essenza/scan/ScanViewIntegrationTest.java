package ro.unibuc.essenza.scan;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.support.CatalogFixture;
import ro.unibuc.essenza.support.ScanFixture;

/** GET /api/v1/scans/{id} carries the perfume or the candidates the result screens need (S04b, S05). */
class ScanViewIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private ScanFixture fixture;
    private long first;
    private long second;
    private long third;

    @BeforeEach
    void setUp() {
        fixture = new ScanFixture(jdbc);
        CatalogFixture catalog = new CatalogFixture(jdbc);
        first = catalog.perfume("Aventus");
        second = catalog.perfume("Sauvage");
        third = catalog.perfume("Bleu");
        jdbc.update("update perfume set concentration = 'EDP', rating_score = 4.2 where id = ?", first);
    }

    @Test
    void matchedScanCarriesThePerfume() throws Exception {
        UUID id = fixture.withResult(ScanStatus.MATCHED, null, first, first, second);

        mvc.perform(get("/api/v1/scans/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MATCHED"))
                .andExpect(jsonPath("$.topScore").value(0.9))
                .andExpect(jsonPath("$.perfume.id").value(first))
                .andExpect(jsonPath("$.perfume.name").value("Aventus"))
                .andExpect(jsonPath("$.perfume.brand").value(org.hamcrest.Matchers.startsWith("Brand ")))
                .andExpect(jsonPath("$.perfume.concentration").value("EDP"))
                .andExpect(jsonPath("$.perfume.ratingScore").value(4.2))
                .andExpect(jsonPath("$.candidates").isEmpty());
    }

    @Test
    void ambiguousScanCarriesTheCandidatesInRankOrder() throws Exception {
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, second, first, third);

        mvc.perform(get("/api/v1/scans/" + id))
                .andExpect(jsonPath("$.status").value("AMBIGUOUS"))
                .andExpect(jsonPath("$.perfume").doesNotExist())
                .andExpect(jsonPath("$.candidates.length()").value(3))
                .andExpect(jsonPath("$.candidates[0].rank").value(1))
                .andExpect(jsonPath("$.candidates[0].perfume.name").value("Sauvage"))
                .andExpect(jsonPath("$.candidates[0].similarity").value(0.9))
                .andExpect(jsonPath("$.candidates[1].perfume.id").value(first))
                .andExpect(jsonPath("$.candidates[2].perfume.name").value("Bleu"));
    }

    @Test
    void confirmedScanCarriesTheChosenPerfume() throws Exception {
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first, second);
        jdbc.update("update scan set status = 'CONFIRMED', matched_perfume_id = ?, confirmed_at = now() where id = ?",
                second, id);

        mvc.perform(get("/api/v1/scans/" + id))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.perfume.name").value("Sauvage"))
                .andExpect(jsonPath("$.candidates").isEmpty());
    }

    @Test
    void notFoundScanHasNeitherPerfumeNorCandidates() throws Exception {
        UUID id = fixture.withResult(ScanStatus.NOT_FOUND, null, null, first);

        mvc.perform(get("/api/v1/scans/" + id))
                .andExpect(jsonPath("$.status").value("NOT_FOUND"))
                .andExpect(jsonPath("$.perfume").doesNotExist())
                .andExpect(jsonPath("$.candidates").isEmpty());
    }
}
