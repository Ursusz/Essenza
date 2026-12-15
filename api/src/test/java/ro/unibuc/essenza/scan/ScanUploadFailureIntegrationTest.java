package ro.unibuc.essenza.scan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.scan.service.PhotoStorage;
import ro.unibuc.essenza.support.ScanFixture;
import ro.unibuc.essenza.support.TestPhotos;

/**
 * If S3 fails while the photo is still a draft, no scan is kept; once it was sent (PROCESSING), the scan
 * is marked ERROR (design report, 3.2 stage 1).
 */
class ScanUploadFailureIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private PhotoStorage storage;

    @Test
    void failedDraftUploadKeepsNoScan() throws Exception {
        doThrow(new RuntimeException("S3 down")).when(storage).put(anyString(), any(), anyString());
        Long before = jdbc.queryForObject("select count(*) from scan", Long.class);

        mvc.perform(multipart("/api/v1/scans")
                        .file(new MockMultipartFile("photo", "p.jpg", "image/jpeg", TestPhotos.jpeg(100, 100))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("UPLOAD_FAILED"));

        assertThat(jdbc.queryForObject("select count(*) from scan", Long.class)).isEqualTo(before);
    }

    @Test
    void failedUploadOfASentPhotoMarksScanError() throws Exception {
        UUID draft = new ScanFixture(jdbc).draft(null);
        when(storage.get("drafts/" + draft))
                .thenReturn(Optional.of(new PhotoStorage.StoredObject(TestPhotos.jpeg(100, 100), "image/jpeg")));
        doThrow(new RuntimeException("S3 down")).when(storage).put(anyString(), any(), anyString());

        mvc.perform(post("/api/v1/scans/" + draft + "/submit"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("UPLOAD_FAILED"));

        assertThat(jdbc.queryForObject("select status from scan where id = ?", String.class, draft))
                .isEqualTo("ERROR");
    }
}
