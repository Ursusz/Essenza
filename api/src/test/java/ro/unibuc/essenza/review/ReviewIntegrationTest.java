package ro.unibuc.essenza.review;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.support.Accounts;
import ro.unibuc.essenza.support.Accounts.Account;
import ro.unibuc.essenza.support.CatalogFixture;
import ro.unibuc.essenza.support.Community;
import ro.unibuc.essenza.support.ScanFixture;
import ro.unibuc.essenza.support.TestPhotos;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;

/** Reviews: publishing, aggregates, XP and the influencer-first list (design report 3.3, 3.5, 8.3). */
class ReviewIntegrationTest extends IntegrationTest {

    private static final String LONG_TEXT =
            "Deschidere proaspătă cu bergamotă, apoi un fond lemnos care ține toată ziua pe piele, fără să obosească.";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private S3Client s3;

    @Autowired
    private EssenzaProperties properties;

    private Accounts accounts;
    private Community community;
    private long perfume;

    @BeforeEach
    void setUp() {
        try {
            s3.createBucket(b -> b.bucket(properties.aws().bucket()));
        } catch (BucketAlreadyOwnedByYouException alreadyCreated) {
            // created by an earlier test
        }
        accounts = new Accounts(mvc);
        community = new Community(jdbc);
        perfume = new CatalogFixture(jdbc).perfume("Reviewed");
    }

    @Test
    void shortReviewEarnsTheBaseXpAndUpdatesTheBayesianScore() throws Exception {
        Account member = accounts.member();

        publish(member, review(5, 4, "[\"WINTER\"]", "Frumos."), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.review.rating").value(5))
                .andExpect(jsonPath("$.review.author.id").value(member.id()))
                .andExpect(jsonPath("$.review.author.influencer").value(false))
                .andExpect(jsonPath("$.xpAwarded").value(20))
                .andExpect(jsonPath("$.level").value(2))
                .andExpect(jsonPath("$.newBadges", contains("First Sniff")));

        // m = 3.8, C = 5: (5 * 3.8 + 5) / 6 = 4.0
        mvc.perform(get("/api/v1/perfumes/{id}", perfume))
                .andExpect(jsonPath("$.ratingCount").value(1))
                .andExpect(jsonPath("$.ratingScore", closeTo(4.0, 1e-9)))
                .andExpect(jsonPath("$.longevityAvg", closeTo(4.0, 1e-9)))
                .andExpect(jsonPath("$.seasonShare.WINTER", closeTo(1.0, 1e-9)))
                .andExpect(jsonPath("$.seasonShare.SUMMER", closeTo(0.0, 1e-9)));
    }

    @Test
    void textPhotoAndRecentScanEarnEveryBonus() throws Exception {
        Account member = accounts.member();
        ScanFixture scans = new ScanFixture(jdbc);
        java.util.UUID scan = scans.withResult(ScanStatus.MATCHED, member.id(), perfume, perfume);
        jdbc.update("UPDATE scan SET status = 'CONFIRMED', confirmed_at = now() WHERE id = ?", scan);

        // 10 base + 15 text + 10 photo + 5 after scan, plus the quests "Scrie o recenzie" (10) and the
        // weekly photo review (15).
        String body = publish(member, review(4, 5, "[]", LONG_TEXT), TestPhotos.jpeg(120, 90))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.xpAwarded").value(65))
                .andExpect(jsonPath("$.completedQuests", contains("Scrie o recenzie", "Scrie o recenzie cu poză")))
                .andExpect(jsonPath("$.review.photoUrl").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String photoUrl = com.jayway.jsonpath.JsonPath.read(body, "$.review.photoUrl");
        mvc.perform(get(photoUrl))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"));
    }

    @Test
    void secondReviewOfTheSamePerfumeIsAConflictWithoutXp() throws Exception {
        Account member = accounts.member();
        publish(member, review(3, 3, "[]", ""), null).andExpect(status().isCreated());

        publish(member, review(4, 4, "[]", ""), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_EXISTS"));
        mvc.perform(get("/api/v1/auth/me").with(member.bearer())).andExpect(jsonPath("$.xpTotal").value(20));
    }

    @Test
    void invalidReviewIsRejected() throws Exception {
        publish(accounts.member(), review(6, 0, "[]", ""), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.rating").exists());
    }

    @Test
    void visitorsCannotPublish() throws Exception {
        mvc.perform(multipart("/api/v1/perfumes/{id}/reviews", perfume).file(jsonPart(review(5, 5, "[]", ""))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void influencerReviewsComeFirstAndTheSeasonFilterAppliesToBoth() throws Exception {
        Account influencer = accounts.member();
        Account older = accounts.member();
        Account newer = accounts.member();
        publish(influencer, review(4, 3, "[\"SUMMER\"]", "Influencer"), null);
        publish(older, review(3, 3, "[\"WINTER\"]", "Mai vechi"), null);
        publish(newer, review(5, 3, "[\"SUMMER\"]", "Mai nou"), null);
        community.role(influencer.id(), "INFLUENCER");

        mvc.perform(get("/api/v1/perfumes/{id}/reviews", perfume))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].body", contains("Influencer", "Mai nou", "Mai vechi")))
                .andExpect(jsonPath("$[0].author.influencer").value(true));

        mvc.perform(get("/api/v1/perfumes/{id}/reviews", perfume).param("season", "SUMMER"))
                .andExpect(jsonPath("$[*].body", contains("Influencer", "Mai nou")));

        community.role(influencer.id(), "MEMBER");
        mvc.perform(get("/api/v1/perfumes/{id}/reviews", perfume))
                .andExpect(jsonPath("$[*].body", contains("Mai nou", "Mai vechi", "Influencer")));
    }

    private ResultActions publish(Account member, String json, byte[] photo) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/api/v1/perfumes/{id}/reviews", perfume)
                .file(jsonPart(json));
        if (photo != null) {
            request.file(new MockMultipartFile("photo", "review.jpg", "image/jpeg", photo));
        }
        return mvc.perform(request.with(member.bearer()));
    }

    private static MockMultipartFile jsonPart(String json) {
        return new MockMultipartFile("review", "", "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    private static String review(int rating, int longevity, String seasons, String body) {
        return "{\"rating\": " + rating + ", \"longevity\": " + longevity + ", \"seasons\": " + seasons
                + ", \"body\": \"" + body + "\"}";
    }
}
