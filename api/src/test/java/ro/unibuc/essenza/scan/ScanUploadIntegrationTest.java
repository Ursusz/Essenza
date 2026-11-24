package ro.unibuc.essenza.scan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.repository.ScanRepository;
import ro.unibuc.essenza.support.ScanFixture;
import ro.unibuc.essenza.support.TestPhotos;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

/** POST /api/v1/scans and GET /api/v1/scans/{id} (design report, 3.2 stage 1 and 8.1). */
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

    @BeforeEach
    void createBucket() {
        try {
            s3.createBucket(b -> b.bucket(properties.aws().bucket()));
        } catch (BucketAlreadyOwnedByYouException alreadyCreated) {
            // created by an earlier test
        }
    }

    @Test
    void registersScanAndUploadsPhoto() throws Exception {
        byte[] photo = TestPhotos.jpeg(800, 600);

        String body = upload(photo, "IMG_0001.HEIC")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/v1/scans/")))
                .andReturn().getResponse().getContentAsString();
        UUID scanId = UUID.fromString(JSON.readTree(body).path("scanId").asText());

        Scan scan = scans.findById(scanId).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.PROCESSING);
        assertThat(scan.getUserId()).isNull();
        // Named after the scan id, never after the client's file name.
        assertThat(scan.getImageKey()).isEqualTo("uploads/" + scanId);

        HeadObjectResponse head = s3.headObject(b -> b.bucket(properties.aws().bucket()).key("uploads/" + scanId));
        assertThat(head.contentLength()).isEqualTo(photo.length);
        assertThat(head.contentType()).isEqualTo("image/jpeg");
    }

    @Test
    void keepsTheMemberOfAnAuthenticatedScan() throws Exception {
        long member = new ScanFixture(jdbc).member();

        String body = mvc.perform(multipart("/api/v1/scans")
                        .file(new MockMultipartFile("photo", "p.png", "image/png", TestPhotos.png(500, 500)))
                        .with(authentication(new UsernamePasswordAuthenticationToken(member, null, List.of()))))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        UUID scanId = UUID.fromString(JSON.readTree(body).path("scanId").asText());
        assertThat(scans.findById(scanId).orElseThrow().getUserId()).isEqualTo(member);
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
        jdbc.update("update scan set created_at = now() - interval '31 seconds' where id = ?", id);

        mvc.perform(get("/api/v1/scans/" + id)).andExpect(jsonPath("$.status").value("ERROR"));

        assertThat(scans.findById(id).orElseThrow().getStatus()).isEqualTo(ScanStatus.ERROR);
    }

    @Test
    void unknownScanIsNotFound() throws Exception {
        mvc.perform(get("/api/v1/scans/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private ResultActions upload(byte[] content, String fileName) throws Exception {
        return mvc.perform(multipart("/api/v1/scans")
                .file(new MockMultipartFile("photo", fileName, "image/jpeg", content)));
    }
}
