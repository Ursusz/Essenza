package ro.unibuc.essenza.scan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.common.config.ApiPaths;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanCandidate;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.repository.ScanCandidateRepository;
import ro.unibuc.essenza.scan.repository.ScanRepository;
import ro.unibuc.essenza.support.CatalogFixture;
import ro.unibuc.essenza.support.ScanFixture;
import ro.unibuc.essenza.support.TestVectors;

/** Recognition decision (design report, 3.2) on a mocked catalog; the photo is always {@link TestVectors#query()}. */
class RecognitionDecisionIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ScanRepository scans;

    @Autowired
    private ScanCandidateRepository candidates;

    private CatalogFixture catalog;
    private String modelVersion;

    @BeforeEach
    void setUp() {
        catalog = new CatalogFixture(jdbc);
        modelVersion = CatalogFixture.newModelVersion();
    }

    @Test
    void clearWinnerIsMatched() throws Exception {
        long sauvage = catalog.perfume("Sauvage");
        long bleu = catalog.perfume("Bleu");
        catalog.image(sauvage, TestVectors.similarTo(0.97, 1), modelVersion);
        catalog.image(sauvage, TestVectors.similarTo(0.90, 2), modelVersion);  // second angle, lower score
        catalog.image(bleu, TestVectors.similarTo(0.70, 3), modelVersion);

        Scan scan = analyse();

        assertThat(scan.getStatus()).isEqualTo(ScanStatus.MATCHED);
        assertThat(scan.getMatchedPerfumeId()).isEqualTo(sauvage);
        assertThat(scan.getTopScore()).isCloseTo(0.97, within(1e-4));
        List<ScanCandidate> saved = candidates.findByScanIdOrderByRank(scan.getId());
        assertThat(saved).extracting(ScanCandidate::getPerfumeId).containsExactly(sauvage, bleu);
        assertThat(saved).extracting(ScanCandidate::getRank).containsExactly(1, 2);
        assertThat(saved.get(1).getSimilarity()).isCloseTo(0.70, within(1e-4));
    }

    @Test
    void flankersWithinDeltaAreAmbiguous() throws Exception {
        long edt = catalog.perfume("Eau de Toilette");
        long edp = catalog.perfume("Eau de Parfum");
        long elixir = catalog.perfume("Elixir");
        long other = catalog.perfume("Other");
        catalog.image(edt, TestVectors.similarTo(0.95, 1), modelVersion);
        catalog.image(edp, TestVectors.similarTo(0.93, 2), modelVersion);
        catalog.image(elixir, TestVectors.similarTo(0.80, 3), modelVersion);
        catalog.image(other, TestVectors.similarTo(0.40, 4), modelVersion);

        Scan scan = analyse();

        assertThat(scan.getStatus()).isEqualTo(ScanStatus.AMBIGUOUS);
        assertThat(scan.getMatchedPerfumeId()).isNull();
        assertThat(candidates.findByScanIdOrderByRank(scan.getId()))
                .extracting(ScanCandidate::getPerfumeId).containsExactly(edt, edp, elixir);
    }

    @Test
    void weakBestScoreIsNotFound() throws Exception {
        long perfume = catalog.perfume("Far away");
        catalog.image(perfume, TestVectors.similarTo(0.40, 1), modelVersion);

        Scan scan = analyse();

        assertThat(scan.getStatus()).isEqualTo(ScanStatus.NOT_FOUND);
        assertThat(scan.getTopScore()).isCloseTo(0.40, within(1e-4));
    }

    @Test
    void imagesOfAnotherModelVersionAreIgnored() throws Exception {
        long perfume = catalog.perfume("Old model");
        catalog.image(perfume, TestVectors.similarTo(0.99, 1), CatalogFixture.newModelVersion());

        Scan scan = analyse();

        assertThat(scan.getStatus()).isEqualTo(ScanStatus.NOT_FOUND);
        assertThat(candidates.findByScanIdOrderByRank(scan.getId())).isEmpty();
    }

    @Test
    void runnerUpIsSearchedBeyondTheNeighboursWhenOnePerfumeFillsThemAll() throws Exception {
        // 21 images of the same perfume fill all N = 20 neighbours; the runner-up (0.93) is outside them.
        long dominant = catalog.perfume("Many photos");
        for (int axis = 1; axis <= 21; axis++) {
            catalog.image(dominant, TestVectors.similarTo(0.95, axis), modelVersion);
        }
        long flanker = catalog.perfume("Flanker");
        catalog.image(flanker, TestVectors.similarTo(0.93, 100), modelVersion);

        Scan scan = analyse();

        // With s2 = 0 this would be MATCHED; with the real s2 the gap is 0.02 < delta.
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.AMBIGUOUS);
        assertThat(candidates.findByScanIdOrderByRank(scan.getId()))
                .extracting(ScanCandidate::getPerfumeId).containsExactly(dominant);
    }

    @Test
    void singlePerfumeCatalogUsesZeroRunnerUp() throws Exception {
        long only = catalog.perfume("Only one");
        catalog.image(only, TestVectors.similarTo(0.90, 1), modelVersion);

        assertThat(analyse().getStatus()).isEqualTo(ScanStatus.MATCHED);
    }

    @Test
    void duplicateCallbackDoesNotDuplicateCandidates() throws Exception {
        long perfume = catalog.perfume("Twice");
        catalog.image(perfume, TestVectors.similarTo(0.97, 1), modelVersion);
        UUID id = new ScanFixture(jdbc).processing();

        sendGoodPhoto(id);
        sendGoodPhoto(id);

        assertThat(candidates.findByScanIdOrderByRank(id)).hasSize(1);
    }

    private Scan analyse() throws Exception {
        UUID id = new ScanFixture(jdbc).processing();
        sendGoodPhoto(id);
        return scans.findById(id).orElseThrow();
    }

    // Stands in for scan-processor (Implementare 9, Cojoacă) sending the photo's embedding.
    private void sendGoodPhoto(UUID scanId) throws Exception {
        mvc.perform(post(ApiPaths.INTERNAL + "/scans/" + scanId + "/analysis")
                        .header(ApiPaths.INTERNAL_SECRET_HEADER, INTERNAL_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qualityIssues\": [], \"embedding\": " + TestVectors.toJson(TestVectors.query())
                                + ", \"modelVersion\": \"" + modelVersion + "\"}"))
                .andExpect(status().isNoContent());
    }
}
