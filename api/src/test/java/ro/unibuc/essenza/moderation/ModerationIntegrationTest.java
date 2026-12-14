package ro.unibuc.essenza.moderation;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.support.Accounts;
import ro.unibuc.essenza.support.Accounts.Account;
import ro.unibuc.essenza.support.CatalogFixture;

/** Reports and admin moderation of reviews and articles (F-A01, F-A02). */
class ModerationIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private Accounts accounts;
    private Account admin;
    private long perfume;
    private int good;
    private int bad;

    @BeforeEach
    void setUp() throws Exception {
        accounts = new Accounts(mvc);
        admin = accounts.admin(ADMIN_EMAIL);
        perfume = new CatalogFixture(jdbc).perfume("Moderated");
        good = review(accounts.member(), 5);
        bad = review(accounts.member(), 1);
    }

    @Test
    void reportedReviewIsHiddenByAnAdminAndLeavesTheScore() throws Exception {
        report(accounts.member(), bad, "Spam");
        report(accounts.member(), bad, null);

        mvc.perform(get("/api/v1/admin/moderation/reports").with(admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.targetId == " + bad + ")].reports").value(hasItem(2)))
                .andExpect(jsonPath("$[?(@.targetId == " + bad + ")].perfume.id").value(hasItem((int) perfume)));

        mvc.perform(post("/api/v1/admin/moderation/REVIEW/{id}/hide", bad).with(admin.bearer()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/perfumes/{id}/reviews", perfume))
                .andExpect(jsonPath("$[*].id", not(hasItem(bad))));
        // Only the 5-star review is left: (5 * 3.8 + 5) / 6 = 4.0
        mvc.perform(get("/api/v1/perfumes/{id}", perfume))
                .andExpect(jsonPath("$.ratingCount").value(1))
                .andExpect(jsonPath("$.ratingScore", closeTo(4.0, 1e-9)));
        mvc.perform(get("/api/v1/admin/moderation/reports").with(admin.bearer()))
                .andExpect(jsonPath("$[*].targetId", not(hasItem(bad))));

        mvc.perform(get("/api/v1/admin/moderation/hidden").with(admin.bearer()))
                .andExpect(jsonPath("$[*].targetId", hasItem(bad)));
        mvc.perform(post("/api/v1/admin/moderation/REVIEW/{id}/restore", bad).with(admin.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/perfumes/{id}", perfume)).andExpect(jsonPath("$.ratingCount").value(2));
    }

    @Test
    void dismissingKeepsTheReview() throws Exception {
        report(accounts.member(), good, "Nu sunt de acord");
        mvc.perform(post("/api/v1/admin/moderation/REVIEW/{id}/dismiss", good).with(admin.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/moderation/reports").with(admin.bearer()))
                .andExpect(jsonPath("$[*].targetId", not(hasItem(good))));
        mvc.perform(get("/api/v1/perfumes/{id}/reviews", perfume)).andExpect(jsonPath("$[*].id", hasItem(good)));
    }

    @Test
    void moderationIsForAdminsAndReportsForMembers() throws Exception {
        Account member = accounts.member();
        mvc.perform(get("/api/v1/admin/moderation/reports").with(member.bearer())).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/moderation/REVIEW/{id}/hide", bad).with(member.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/reviews/{id}/report", bad)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/reviews/{id}/report", 987654321L).with(member.bearer()))
                .andExpect(status().isNotFound());
    }

    private void report(Account member, int reviewId, String reason) throws Exception {
        mvc.perform(post("/api/v1/reviews/{id}/report", reviewId).with(member.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reason == null ? "{}" : "{\"reason\": \"" + reason + "\"}"))
                .andExpect(status().isNoContent());
    }

    private int review(Account author, int rating) throws Exception {
        String json = "{\"rating\": " + rating + ", \"longevity\": 3, \"seasons\": [], \"body\": \"\"}";
        String body = mvc.perform(multipart("/api/v1/perfumes/{id}/reviews", perfume)
                        .file(new MockMultipartFile("review", "", "application/json",
                                json.getBytes(StandardCharsets.UTF_8)))
                        .with(author.bearer()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.review.id");
    }
}
