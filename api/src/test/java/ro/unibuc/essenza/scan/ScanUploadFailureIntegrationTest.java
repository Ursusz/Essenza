package ro.unibuc.essenza.scan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.scan.service.PhotoStorage;
import ro.unibuc.essenza.support.TestPhotos;

/** If the upload to S3 fails, the scan already registered is marked ERROR (design report, 3.2 stage 1). */
class ScanUploadFailureIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private PhotoStorage storage;

    @Test
    void failedUploadMarksScanError() throws Exception {
        doThrow(new RuntimeException("S3 down")).when(storage).put(anyString(), any(), anyString());
        Long errorsBefore = jdbc.queryForObject("select count(*) from scan where status = 'ERROR'", Long.class);

        mvc.perform(multipart("/api/v1/scans")
                        .file(new MockMultipartFile("photo", "p.jpg", "image/jpeg", TestPhotos.jpeg(100, 100))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("UPLOAD_FAILED"));

        Long errorsAfter = jdbc.queryForObject("select count(*) from scan where status = 'ERROR'", Long.class);
        assertThat(errorsAfter).isEqualTo(errorsBefore + 1);
    }
}
