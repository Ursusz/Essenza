package ro.unibuc.essenza.scan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.repository.ScanRepository;
import ro.unibuc.essenza.scan.service.ScanResultService;
import ro.unibuc.essenza.support.CatalogFixture;
import ro.unibuc.essenza.support.ScanFixture;

/** POST /api/v1/scans/{id}/confirm and /reject (design report, 8.5, 8.6), without XP until Sprint 4. */
class ScanResultIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ScanRepository scans;

    @Autowired
    private ScanResultService resultService;

    private ScanFixture fixture;
    private long first;
    private long second;

    @BeforeEach
    void setUp() {
        fixture = new ScanFixture(jdbc);
        CatalogFixture catalog = new CatalogFixture(jdbc);
        first = catalog.perfume("First");
        second = catalog.perfume("Second");
    }

    @Test
    void confirmsMatchedScanWithoutBody() throws Exception {
        UUID id = fixture.withResult(ScanStatus.MATCHED, null, first, first, second);

        mvc.perform(post(confirmPath(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.perfumeId").value(first))
                .andExpect(jsonPath("$.xpAwarded").value(0));

        Scan scan = scans.findById(id).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.CONFIRMED);
        assertThat(scan.getMatchedPerfumeId()).isEqualTo(first);
        assertThat(scan.getConfirmedAt()).isNotNull();
    }

    @Test
    void confirmsChosenCandidateOfAmbiguousScan() throws Exception {
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first, second);

        confirm(id, second).andExpect(status().isOk()).andExpect(jsonPath("$.perfumeId").value(second));

        assertThat(scans.findById(id).orElseThrow().getMatchedPerfumeId()).isEqualTo(second);
    }

    @Test
    void ambiguousScanRequiresACandidate() throws Exception {
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first, second);

        mvc.perform(post(confirmPath(id)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CANDIDATE_REQUIRED"));
    }

    @Test
    void perfumeOutsideTheCandidatesIsRejected() throws Exception {
        long outsider = new CatalogFixture(jdbc).perfume("Outsider");
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first, second);

        confirm(id, outsider)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NOT_A_CANDIDATE"));
        assertThat(scans.findById(id).orElseThrow().getStatus()).isEqualTo(ScanStatus.AMBIGUOUS);
    }

    @Test
    void repeatedConfirmationOfTheSamePerfumeIsANoOp() throws Exception {
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first, second);
        confirm(id, first).andExpect(status().isOk());

        confirm(id, first).andExpect(status().isOk()).andExpect(jsonPath("$.xpAwarded").value(0));
        mvc.perform(post(confirmPath(id))).andExpect(status().isOk());
    }

    @Test
    void confirmingAnotherPerfumeAfterConfirmationIsAConflict() throws Exception {
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first, second);
        confirm(id, first).andExpect(status().isOk());

        confirm(id, second).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_SCAN_STATE"));
    }

    @Test
    void scansWithoutAResultCannotBeConfirmed() throws Exception {
        for (ScanStatus state : List.of(ScanStatus.PROCESSING, ScanStatus.NOT_FOUND,
                ScanStatus.REJECTED_QUALITY, ScanStatus.ERROR)) {
            UUID id = fixture.withResult(state, null, null);
            mvc.perform(post(confirmPath(id))).andExpect(status().isConflict());
        }
    }

    @Test
    void concurrentConfirmationsSucceedOnce() throws Exception {
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first, second);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Future<Long>> results = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                long chosen = i % 2 == 0 ? first : second;
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        return resultService.confirm(id, chosen).perfumeId();
                    } catch (RuntimeException conflict) {
                        return null;
                    }
                }));
            }
            start.countDown();

            List<Long> confirmed = new ArrayList<>();
            for (Future<Long> result : results) {
                Long perfumeId = result.get();
                if (perfumeId != null) {
                    confirmed.add(perfumeId);
                }
            }
            // Every successful answer names the single perfume that won; the others got 409.
            long winner = scans.findById(id).orElseThrow().getMatchedPerfumeId();
            assertThat(confirmed).isNotEmpty().containsOnly(winner);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void memberScanCanOnlyBeAnsweredByItsOwner() throws Exception {
        long owner = fixture.member();
        long stranger = fixture.member();
        UUID id = fixture.withResult(ScanStatus.MATCHED, owner, first, first);

        mvc.perform(post(confirmPath(id))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SCAN_NOT_OWNED"));
        mvc.perform(post(confirmPath(id)).with(asMember(stranger))).andExpect(status().isForbidden());
        mvc.perform(post(rejectPath(id)).with(asMember(stranger))).andExpect(status().isForbidden());

        mvc.perform(post(confirmPath(id)).with(asMember(owner))).andExpect(status().isOk());
    }

    @Test
    void anonymousScanCanBeConfirmedByAMember() throws Exception {
        UUID id = fixture.withResult(ScanStatus.MATCHED, null, first, first);

        mvc.perform(post(confirmPath(id)).with(asMember(fixture.member())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.xpAwarded").value(0));
    }

    @Test
    void rejectingAMatchShowsTheCandidates() throws Exception {
        UUID id = fixture.withResult(ScanStatus.MATCHED, null, first, first, second);

        mvc.perform(post(rejectPath(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AMBIGUOUS"));

        Scan scan = scans.findById(id).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.AMBIGUOUS);
        assertThat(scan.getMatchedPerfumeId()).isNull();
    }

    @Test
    void rejectingAllCandidatesIsNotFound() throws Exception {
        UUID id = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first, second);

        mvc.perform(post(rejectPath(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NOT_FOUND"));
    }

    @Test
    void rejectIsAConflictInOtherStates() throws Exception {
        UUID notFound = fixture.withResult(ScanStatus.NOT_FOUND, null, null);
        mvc.perform(post(rejectPath(notFound))).andExpect(status().isConflict());

        UUID confirmed = fixture.withResult(ScanStatus.AMBIGUOUS, null, null, first);
        confirm(confirmed, first).andExpect(status().isOk());
        mvc.perform(post(rejectPath(confirmed))).andExpect(status().isConflict());
    }

    @Test
    void unknownScanIsNotFound() throws Exception {
        mvc.perform(post(confirmPath(UUID.randomUUID()))).andExpect(status().isNotFound());
        mvc.perform(post(rejectPath(UUID.randomUUID()))).andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.ResultActions confirm(UUID id, long perfumeId) throws Exception {
        MockHttpServletRequestBuilder request = post(confirmPath(id))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"perfumeId\": " + perfumeId + "}");
        return mvc.perform(request);
    }

    // Until the JWT filter exists (Sprint 3), a member is simulated by putting the user id in the security context.
    private static org.springframework.test.web.servlet.request.RequestPostProcessor asMember(long userId) {
        return authentication(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    private static String confirmPath(UUID id) {
        return "/api/v1/scans/" + id + "/confirm";
    }

    private static String rejectPath(UUID id) {
        return "/api/v1/scans/" + id + "/reject";
    }
}
