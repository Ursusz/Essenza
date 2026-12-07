package ro.unibuc.essenza.scan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.common.config.ApiPaths;
import ro.unibuc.essenza.scan.domain.QualityIssue;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.dto.ScanAnalysisRequest;
import ro.unibuc.essenza.scan.repository.ScanRepository;
import ro.unibuc.essenza.scan.service.ScanAnalysisService;
import ro.unibuc.essenza.scan.service.ScanAnalysisService.Outcome;
import ro.unibuc.essenza.support.CatalogFixture;
import ro.unibuc.essenza.support.ScanFixture;
import ro.unibuc.essenza.support.TestVectors;

/** The MockMvc calls play the role of scan-processor (Cojoacă), which isn't available yet. */
class InternalScanAnalysisIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ScanRepository scans;

    @Autowired
    private ScanAnalysisService analysisService;

    @Test
    void poorQualityPhotoMovesScanToRejectedQuality() throws Exception {
        UUID id = givenProcessingScan();

        callback(id, """
                {"qualityIssues": ["BLURRY", "TOO_DARK"], "qualityScore": 42.5}
                """).andExpect(status().isNoContent());

        Scan scan = scans.findById(id).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.REJECTED_QUALITY);
        assertThat(scan.getQualityIssues()).containsExactly("BLURRY", "TOO_DARK");
        assertThat(scan.getQualityScore()).isEqualTo(42.5);
    }

    @Test
    void goodQualityPhotoWithEmptyCatalogIsNotFound() throws Exception {
        UUID id = givenProcessingScan();

        callback(id, goodPhoto()).andExpect(status().isNoContent());

        Scan scan = scans.findById(id).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.NOT_FOUND);
        assertThat(scan.getQualityIssues()).isEmpty();
        assertThat(scan.getQualityScore()).isEqualTo(310.0);
        assertThat(scan.getTopScore()).isNull();
    }

    @Test
    void goodQualityPhotoWithoutEmbeddingIsBadRequest() throws Exception {
        UUID id = givenProcessingScan();

        callback(id, "{\"qualityIssues\": []}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        assertThat(scans.findById(id).orElseThrow().getStatus()).isEqualTo(ScanStatus.PROCESSING);
    }

    @Test
    void callbackAfterTimeoutIsIgnored() throws Exception {
        UUID id = givenProcessingScan();
        new ScanFixture(jdbc).markTimedOut(id);  // mock of GET /scans/{id} marking it ERROR after 30 s

        callback(id, "{\"qualityIssues\": [\"BLURRY\"]}").andExpect(status().isNoContent());

        assertThat(scans.findById(id).orElseThrow().getStatus()).isEqualTo(ScanStatus.ERROR);
    }

    @Test
    void repeatedCallbackIsIgnored() throws Exception {
        UUID id = givenProcessingScan();
        callback(id, "{\"qualityIssues\": [\"LOW_RESOLUTION\"]}").andExpect(status().isNoContent());

        callback(id, goodPhoto()).andExpect(status().isNoContent());

        Scan scan = scans.findById(id).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.REJECTED_QUALITY);
        assertThat(scan.getQualityIssues()).containsExactly("LOW_RESOLUTION");
    }

    @Test
    void concurrentCallbacksChangeTheScanExactlyOnce() throws Exception {
        UUID id = givenProcessingScan();
        String modelVersion = CatalogFixture.newModelVersion();
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<Outcome>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                ScanAnalysisRequest request = i % 2 == 0
                        ? new ScanAnalysisRequest(List.of(QualityIssue.BLURRY), null, null, null)
                        : new ScanAnalysisRequest(List.of(), null, TestVectors.query(), modelVersion);
                Callable<Outcome> call = () -> {
                    start.await();
                    return analysisService.applyAnalysis(id, request);
                };
                results.add(pool.submit(call));
            }
            start.countDown();

            List<Outcome> outcomes = new ArrayList<>();
            for (Future<Outcome> result : results) {
                outcomes.add(result.get());
            }
            assertThat(outcomes).containsOnlyOnce(Outcome.APPLIED);
            assertThat(scans.findById(id).orElseThrow().getStatus())
                    .isIn(ScanStatus.REJECTED_QUALITY, ScanStatus.NOT_FOUND);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void unknownScanIsNotFound() throws Exception {
        callback(UUID.randomUUID(), "{\"qualityIssues\": [\"BLURRY\"]}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void missingSecretIsUnauthorized() throws Exception {
        UUID id = givenProcessingScan();
        mvc.perform(post(analysisPath(id))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qualityIssues\": []}"))
                .andExpect(status().isUnauthorized());
        assertThat(scans.findById(id).orElseThrow().getStatus()).isEqualTo(ScanStatus.PROCESSING);
    }

    @Test
    void wrongSecretIsUnauthorized() throws Exception {
        UUID id = givenProcessingScan();
        mvc.perform(post(analysisPath(id))
                        .header(ApiPaths.INTERNAL_SECRET_HEADER, "wrong")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qualityIssues\": []}"))
                .andExpect(status().isUnauthorized());
        assertThat(scans.findById(id).orElseThrow().getStatus()).isEqualTo(ScanStatus.PROCESSING);
    }

    @Test
    void internalEndpointIsNotServedUnderPublicPrefix() throws Exception {
        UUID id = givenProcessingScan();
        mvc.perform(post(ApiPaths.PUBLIC_V1 + analysisPath(id))
                        .header(ApiPaths.INTERNAL_SECRET_HEADER, INTERNAL_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qualityIssues\": []}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownQualityIssueIsBadRequest() throws Exception {
        callback(givenProcessingScan(), "{\"qualityIssues\": [\"NOISY\"]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingQualityIssuesIsBadRequest() throws Exception {
        callback(givenProcessingScan(), "{\"qualityScore\": 10}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.qualityIssues").exists());
    }

    @Test
    void embeddingWithWrongDimensionsIsBadRequest() throws Exception {
        UUID id = givenProcessingScan();
        callback(id, "{\"qualityIssues\": [], \"embedding\": " + vectorJson(512)
                + ", \"modelVersion\": \"clip-vitb32-v0\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_EMBEDDING"));
        assertThat(scans.findById(id).orElseThrow().getStatus()).isEqualTo(ScanStatus.PROCESSING);
    }

    @Test
    void embeddingWithoutModelVersionIsBadRequest() throws Exception {
        callback(givenProcessingScan(), "{\"qualityIssues\": [], \"embedding\": " + vectorJson(1024) + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void malformedScanIdIsBadRequest() throws Exception {
        mvc.perform(post(ApiPaths.INTERNAL + "/scans/not-a-uuid/analysis")
                        .header(ApiPaths.INTERNAL_SECRET_HEADER, INTERNAL_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qualityIssues\": []}"))
                .andExpect(status().isBadRequest());
    }

    private UUID givenProcessingScan() {
        return new ScanFixture(jdbc).processing();
    }

    private ResultActions callback(UUID id, String json) throws Exception {
        return mvc.perform(post(analysisPath(id))
                .header(ApiPaths.INTERNAL_SECRET_HEADER, INTERNAL_SECRET)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static String analysisPath(UUID id) {
        return ApiPaths.INTERNAL + "/scans/" + id + "/analysis";
    }

    private static String vectorJson(int dimensions) {
        float[] vector = new float[dimensions];
        vector[0] = 1;
        return TestVectors.toJson(vector);
    }

    private static String goodPhoto() {
        return "{\"qualityIssues\": [], \"qualityScore\": 310.0, \"embedding\": "
                + TestVectors.toJson(TestVectors.query())
                + ", \"modelVersion\": \"" + CatalogFixture.newModelVersion() + "\"}";
    }
}
