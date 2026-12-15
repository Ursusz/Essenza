package ro.unibuc.essenza.scan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.repository.ScanRepository;
import ro.unibuc.essenza.scan.service.ScanUploadService;
import ro.unibuc.essenza.support.ScanFixture;
import ro.unibuc.essenza.support.TestPhotos;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * POST /api/v1/scans (draft), POST /scans/{id}/submit, DELETE /scans/{id} and GET /scans/{id}
 * (design report, 3.2 stage 1 and 8.1).
 */
class ScanUploadIntegrationTest extends IntegrationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ScanRepository scans;

    @Autowired
    private S3Client s3;

    @Autowired
    private EssenzaProperties properties;

    @Autowired
    private ScanUploadService uploadService;

    @BeforeEach
    void createBucket() {
        try {
            s3.createBucket(b -> b.bucket(properties.aws().bucket()));
        } catch (BucketAlreadyOwnedByYouException alreadyCreated) {
            // created by an earlier test
        }
    }

    @Test
    void keepsThePhotoAsADraft() throws Exception {
        byte[] photo = TestPhotos.jpeg(800, 600);

        String body = upload(photo, "IMG_0001.HEIC")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/v1/scans/")))
                .andReturn().getResponse().getContentAsString();
        UUID scanId = scanId(body);

        Scan scan = scans.findById(scanId).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.DRAFT);
        assertThat(scan.getUserId()).isNull();
        assertThat(scan.getSubmittedAt()).isNull();
        // Named after the scan id, never after the client's file name; outside uploads/, so not analysed yet.
        assertThat(scan.getImageKey()).isEqualTo("drafts/" + scanId);

        HeadObjectResponse head = head("drafts/" + scanId);
        assertThat(head.contentLength()).isEqualTo(photo.length);
        assertThat(head.contentType()).isEqualTo("image/jpeg");
        assertNoObject("uploads/" + scanId);
    }

    @Test
    void submitMovesThePhotoToUploads() throws Exception {
        byte[] photo = TestPhotos.jpeg(800, 600);
        UUID scanId = draft(photo);

        mvc.perform(post("/api/v1/scans/" + scanId + "/submit"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.scanId").value(scanId.toString()))
                .andExpect(jsonPath("$.status").value("PROCESSING"));

        Scan scan = scans.findById(scanId).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.PROCESSING);
        assertThat(scan.getImageKey()).isEqualTo("uploads/" + scanId);
        assertThat(scan.getSubmittedAt()).isNotNull();
        HeadObjectResponse head = head("uploads/" + scanId);
        assertThat(head.contentLength()).isEqualTo(photo.length);
        assertThat(head.contentType()).isEqualTo("image/jpeg");
        assertNoObject("drafts/" + scanId);
    }

    @Test
    void repeatedSubmitChangesNothing() throws Exception {
        UUID scanId = draft(TestPhotos.jpeg(800, 600));
        mvc.perform(post("/api/v1/scans/" + scanId + "/submit")).andExpect(status().isAccepted());
        new ScanFixture(jdbc).markTimedOut(scanId);

        mvc.perform(post("/api/v1/scans/" + scanId + "/submit"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("ERROR"));
    }

    @Test
    void discardDeletesTheDraftAndItsPhoto() throws Exception {
        UUID scanId = draft(TestPhotos.jpeg(800, 600));

        mvc.perform(delete("/api/v1/scans/" + scanId)).andExpect(status().isNoContent());

        assertThat(scans.findById(scanId)).isEmpty();
        assertNoObject("drafts/" + scanId);
        mvc.perform(post("/api/v1/scans/" + scanId + "/submit")).andExpect(status().isNotFound());
    }

    @Test
    void sentScanCannotBeDiscarded() throws Exception {
        UUID scanId = new ScanFixture(jdbc).processing();

        mvc.perform(delete("/api/v1/scans/" + scanId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_SCAN_STATE"));
    }

    @Test
    void memberDraftCanOnlyBeSentOrDiscardedByItsOwner() throws Exception {
        ScanFixture fixture = new ScanFixture(jdbc);
        long owner = fixture.member();
        long other = fixture.member();
        UUID scanId = fixture.draft(owner);

        mvc.perform(post("/api/v1/scans/" + scanId + "/submit").with(as(other)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SCAN_NOT_OWNED"));
        mvc.perform(post("/api/v1/scans/" + scanId + "/submit")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/scans/" + scanId).with(as(other))).andExpect(status().isForbidden());

        assertThat(scans.findById(scanId).orElseThrow().getStatus()).isEqualTo(ScanStatus.DRAFT);
    }

    @Test
    void draftWithoutItsPhotoHasExpired() throws Exception {
        UUID scanId = new ScanFixture(jdbc).draft(null);

        mvc.perform(post("/api/v1/scans/" + scanId + "/submit"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("DRAFT_EXPIRED"));

        assertThat(scans.findById(scanId)).isEmpty();
    }

    @Test
    void processingTimeoutCountsFromTheSubmit() throws Exception {
        UUID scanId = draft(TestPhotos.jpeg(800, 600));
        // The user looked at the photo for a minute before sending it.
        jdbc.update("update scan set created_at = now() - interval '60 seconds' where id = ?", scanId);

        mvc.perform(post("/api/v1/scans/" + scanId + "/submit")).andExpect(status().isAccepted());

        mvc.perform(get("/api/v1/scans/" + scanId)).andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    void abandonedDraftsAreDeleted() throws Exception {
        UUID old = draft(TestPhotos.jpeg(800, 600));
        UUID fresh = draft(TestPhotos.jpeg(800, 600));
        UUID sent = new ScanFixture(jdbc).processing();
        jdbc.update("update scan set created_at = now() - interval '31 minutes' where id in (?, ?)", old, sent);

        uploadService.deleteDraftsCreatedBefore(Instant.now().minus(Duration.ofMinutes(30)));

        assertThat(scans.findById(old)).isEmpty();
        assertNoObject("drafts/" + old);
        assertThat(scans.findById(fresh)).isPresent();
        assertThat(head("drafts/" + fresh).contentLength()).isPositive();
        assertThat(scans.findById(sent)).isPresent();
    }

    @Test
    void keepsTheMemberOfAnAuthenticatedScan() throws Exception {
        long member = new ScanFixture(jdbc).member();

        String body = mvc.perform(multipart("/api/v1/scans")
                        .file(new MockMultipartFile("photo", "p.png", "image/png", TestPhotos.png(500, 500)))
                        .with(as(member)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        UUID scanId = scanId(body);
        assertThat(scans.findById(scanId).orElseThrow().getUserId()).isEqualTo(member);

        mvc.perform(post("/api/v1/scans/" + scanId + "/submit").with(as(member))).andExpect(status().isAccepted());
    }

    @Test
    void rejectsNonImagesWithoutCreatingAScan() throws Exception {
        long before = scans.count();

        upload("%PDF-1.7".getBytes(), "photo.jpg")
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_PHOTO"));

        assertThat(scans.count()).isEqualTo(before);
    }

    @Test
    void requiresThePhotoPart() throws Exception {
        mvc.perform(multipart("/api/v1/scans")
                        .file(new MockMultipartFile("file", "p.jpg", "image/jpeg", TestPhotos.jpeg(10, 10))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsTheCurrentState() throws Exception {
        UUID id = new ScanFixture(jdbc).processing();

        mvc.perform(get("/api/v1/scans/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scanId").value(id.toString()))
                .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    void returnsQualityIssuesOfARejectedPhoto() throws Exception {
        UUID id = new ScanFixture(jdbc).processing();
        jdbc.update("update scan set status = 'REJECTED_QUALITY', quality_issues = '{BLURRY,TOO_DARK}' where id = ?", id);

        mvc.perform(get("/api/v1/scans/" + id))
                .andExpect(jsonPath("$.status").value("REJECTED_QUALITY"))
                .andExpect(jsonPath("$.qualityIssues[0]").value("BLURRY"))
                .andExpect(jsonPath("$.qualityIssues[1]").value("TOO_DARK"));
    }

    @Test
    void marksScanErrorAfterTheProcessingTimeout() throws Exception {
        UUID id = new ScanFixture(jdbc).processing();
        jdbc.update("update scan set submitted_at = now() - interval '31 seconds' where id = ?", id);

        mvc.perform(get("/api/v1/scans/" + id)).andExpect(jsonPath("$.status").value("ERROR"));

        assertThat(scans.findById(id).orElseThrow().getStatus()).isEqualTo(ScanStatus.ERROR);
    }

    @Test
    void unknownScanIsNotFound() throws Exception {
        mvc.perform(get("/api/v1/scans/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private UUID draft(byte[] photo) throws Exception {
        return scanId(upload(photo, "p.jpg").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private static UUID scanId(String body) throws Exception {
        return UUID.fromString(JSON.readTree(body).path("scanId").asText());
    }

    private static RequestPostProcessor as(long userId) {
        return authentication(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    private HeadObjectResponse head(String key) {
        return s3.headObject(b -> b.bucket(properties.aws().bucket()).key(key));
    }

    private void assertNoObject(String key) {
        assertThatThrownBy(() -> head(key))
                .isInstanceOfSatisfying(S3Exception.class, e -> assertThat(e.statusCode()).isEqualTo(404));
    }

    private ResultActions upload(byte[] content, String fileName) throws Exception {
        return mvc.perform(multipart("/api/v1/scans")
                .file(new MockMultipartFile("photo", fileName, "image/jpeg", content)));
    }
}
