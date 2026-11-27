package ro.unibuc.essenza.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ro.unibuc.essenza.IntegrationTest;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

// The S3 subset used by the API, checked on a real Floci. The ObjectCreated -> Lambda part needs
// the scan-processor image (Cojoaca) and is covered in Sprint 2.
class FlociS3IntegrationTest extends IntegrationTest {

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
    void writesAndReadsScanUpload() {
        String key = "uploads/" + UUID.randomUUID();
        byte[] photo = "fake-jpeg-bytes".getBytes(StandardCharsets.UTF_8);

        s3.putObject(b -> b.bucket(properties.aws().bucket()).key(key).contentType("image/jpeg"),
                RequestBody.fromBytes(photo));

        HeadObjectResponse head = s3.headObject(b -> b.bucket(properties.aws().bucket()).key(key));
        assertThat(head.contentLength()).isEqualTo(photo.length);
        assertThat(head.contentType()).isEqualTo("image/jpeg");

        ResponseBytes<GetObjectResponse> read =
                s3.getObjectAsBytes(b -> b.bucket(properties.aws().bucket()).key(key));
        assertThat(read.asByteArray()).isEqualTo(photo);
    }

    @Test
    void deletesObject() {
        String key = "uploads/" + UUID.randomUUID();
        s3.putObject(b -> b.bucket(properties.aws().bucket()).key(key), RequestBody.fromString("x"));

        s3.deleteObject(b -> b.bucket(properties.aws().bucket()).key(key));

        assertThat(s3.listObjectsV2(b -> b.bucket(properties.aws().bucket()).prefix(key)).contents()).isEmpty();
    }
}
