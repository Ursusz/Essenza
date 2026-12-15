package ro.unibuc.essenza.scan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.common.config.ApiPaths;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.repository.ScanRepository;
import ro.unibuc.essenza.support.CatalogFixture;
import ro.unibuc.essenza.support.ScanFixture;
import ro.unibuc.essenza.support.TestPhotos;
import ro.unibuc.essenza.support.TestVectors;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.Event;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

/**
 * Photo -> S3 -> ObjectCreated event -> callback -> scan state, on a real Floci (design report, 8.1).
 * Mocks: the upload stands in for POST /scans (Apostol); an SQS queue receives the event in place of the
 * scan-processor Lambda (Cojoacă), and the test sends the callback the function would send.
 * The real Lambda invocation is covered once the scan-processor image and init script exist.
 */
class ScanFlowIntegrationTest extends IntegrationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    private S3Client s3;

    @Autowired
    private EssenzaProperties properties;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ScanRepository scans;

    private SqsClient sqs;
    private String queueUrl;

    @BeforeEach
    void subscribeQueueToUploads() {
        EssenzaProperties.Aws aws = properties.aws();
        sqs = SqsClient.builder()
                .endpointOverride(aws.endpoint())
                .region(Region.of(aws.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(aws.accessKeyId(), aws.secretAccessKey())))
                .httpClient(UrlConnectionHttpClient.create())
                .build();
        queueUrl = sqs.createQueue(b -> b.queueName("scan-events-" + UUID.randomUUID())).queueUrl();
        String queueArn = sqs.getQueueAttributes(b -> b.queueUrl(queueUrl)
                .attributeNames(QueueAttributeName.QUEUE_ARN)).attributes().get(QueueAttributeName.QUEUE_ARN);

        try {
            s3.createBucket(b -> b.bucket(aws.bucket()));
        } catch (BucketAlreadyOwnedByYouException alreadyCreated) {
            // created by an earlier test
        }
        // Same trigger the init script must configure for the Lambda: ObjectCreated on uploads/.
        s3.putBucketNotificationConfiguration(b -> b.bucket(aws.bucket())
                .notificationConfiguration(n -> n.queueConfigurations(q -> q
                        .queueArn(queueArn)
                        .events(Event.S3_OBJECT_CREATED)
                        .filter(f -> f.key(k -> k.filterRules(r -> r.name("prefix").value("uploads/")))))));
    }

    @AfterEach
    void closeQueue() {
        sqs.deleteQueue(b -> b.queueUrl(queueUrl));
        sqs.close();
    }

    @Test
    void uploadedPhotoTriggersAnalysisAndRecognition() throws Exception {
        String modelVersion = CatalogFixture.newModelVersion();
        CatalogFixture catalog = new CatalogFixture(jdbc);
        long perfume = catalog.perfume("Flow");
        catalog.image(perfume, TestVectors.similarTo(0.96, 1), modelVersion);
        UUID scanId = new ScanFixture(jdbc).processing();

        upload("uploads/" + scanId);
        UUID notified = receiveUploadedScanId();
        sendAnalysis(notified, "{\"qualityIssues\": [], \"embedding\": "
                + TestVectors.toJson(TestVectors.query()) + ", \"modelVersion\": \"" + modelVersion + "\"}");

        Scan scan = scans.findById(scanId).orElseThrow();
        assertThat(scan.getStatus()).isEqualTo(ScanStatus.MATCHED);
        assertThat(scan.getMatchedPerfumeId()).isEqualTo(perfume);
    }

    @Test
    void uploadedBlurryPhotoIsRejected() throws Exception {
        UUID scanId = new ScanFixture(jdbc).processing();

        upload("uploads/" + scanId);
        sendAnalysis(receiveUploadedScanId(), "{\"qualityIssues\": [\"BLURRY\"], \"qualityScore\": 12.0}");

        assertThat(scans.findById(scanId).orElseThrow().getStatus()).isEqualTo(ScanStatus.REJECTED_QUALITY);
    }

    @Test
    void onlyTheSentPhotoTriggersAnalysis() throws Exception {
        String body = mvc.perform(multipart(ApiPaths.PUBLIC_V1 + "/scans")
                        .file(new MockMultipartFile("photo", "p.jpg", "image/jpeg", TestPhotos.jpeg(400, 400))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID scanId = UUID.fromString(JSON.readTree(body).path("scanId").asText());

        // The draft is under drafts/: no analysis while the user looks at the photo.
        List<Message> early = sqs.receiveMessage(b -> b.queueUrl(queueUrl).waitTimeSeconds(2)).messages();
        assertThat(early.stream().map(Message::body).filter(m -> m.contains(scanId.toString()))).isEmpty();

        mvc.perform(post(ApiPaths.PUBLIC_V1 + "/scans/" + scanId + "/submit")).andExpect(status().isAccepted());

        assertThat(receiveUploadedScanId()).isEqualTo(scanId);
    }

    @Test
    void objectsOutsideUploadsDoNotTriggerAnalysis() {
        upload("catalog/" + UUID.randomUUID());

        List<Message> messages = sqs.receiveMessage(b -> b.queueUrl(queueUrl).waitTimeSeconds(2)).messages();
        assertThat(messages.stream().map(Message::body).filter(body -> body.contains("catalog/"))).isEmpty();
    }

    private void upload(String key) {
        s3.putObject(b -> b.bucket(properties.aws().bucket()).key(key).contentType("image/jpeg"),
                RequestBody.fromBytes(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}));
    }

    /** Waits for the ObjectCreated event, as the Lambda would receive it, and extracts the scan id from the key. */
    private UUID receiveUploadedScanId() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            for (Message message : sqs.receiveMessage(b -> b.queueUrl(queueUrl).waitTimeSeconds(2)).messages()) {
                JsonNode records = JSON.readTree(message.body()).path("Records");
                if (!records.isEmpty()) {
                    String key = records.get(0).path("s3").path("object").path("key").asText();
                    assertThat(records.get(0).path("eventName").asText()).startsWith("ObjectCreated");
                    assertThat(key).startsWith("uploads/");
                    return UUID.fromString(key.substring("uploads/".length()));
                }
            }
        }
        throw new AssertionError("No ObjectCreated event received from " + URI.create(queueUrl));
    }

    private void sendAnalysis(UUID scanId, String json) throws Exception {
        mvc.perform(post(ApiPaths.INTERNAL + "/scans/" + scanId + "/analysis")
                        .header(ApiPaths.INTERNAL_SECRET_HEADER, INTERNAL_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNoContent());
    }
}
