package ro.unibuc.essenza.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.gamification.service.InfluencerService;
import ro.unibuc.essenza.support.Accounts;
import ro.unibuc.essenza.support.Accounts.Account;
import ro.unibuc.essenza.support.Community;

/** Admin and member notifications for reports, perfume requests and the monthly ranking. */
class NotificationIntegrationTest extends IntegrationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private InfluencerService influencers;

    private Accounts accounts;
    private Community community;
    private Account admin;
    private String brand;
    private long perfume;

    @BeforeEach
    void setUp() throws Exception {
        accounts = new Accounts(mvc);
        community = new Community(jdbc);
        admin = accounts.admin(ADMIN_EMAIL);
        brand = "Brand " + UUID.randomUUID().toString().substring(0, 8);
        perfume = community.perfume(brand, "Notificat");
    }

    @Test
    void aReportReachesTheAdminsOnceAndIsConfirmedToTheReporter() throws Exception {
        long review = review(accounts.member());
        Account first = accounts.member();
        Account second = accounts.member();

        report(first, "reviews", review, "Limbaj nepotrivit");

        JsonNode toAdmin = only(about(admin, brand), "CONTENT_REPORTED");
        assertThat(toAdmin.path("title").asText()).isEqualTo("Recenzie raportată");
        assertThat(toAdmin.path("body").asText())
                .isEqualTo("Recenzia lui Test despre " + brand + " Notificat a fost raportată. Motiv: „Limbaj nepotrivit”.");
        assertThat(toAdmin.path("link").asText()).isEqualTo("/admin/moderation");
        assertThat(toAdmin.path("read").asBoolean()).isFalse();

        JsonNode confirmation = only(notifications(first), "REPORT_RECEIVED");
        assertThat(confirmation.path("body").asText()).startsWith("Am primit raportarea ta pentru recenzia lui Test");
        assertThat(confirmation.path("link").asText()).isEqualTo("/perfumes/" + perfume + "/reviews");

        // The second report updates the admin's unread notification instead of adding one.
        report(second, "reviews", review, null);
        assertThat(only(about(admin, brand), "CONTENT_REPORTED").path("body").asText()).endsWith("raportată de 2 ori.");
    }

    @Test
    void hidingAnswersEveryReporterAndSettlesTheAdminNotification() throws Exception {
        long review = review(accounts.member());
        Account first = accounts.member();
        Account second = accounts.member();
        report(first, "reviews", review, null);
        report(second, "reviews", review, "Spam");

        mvc.perform(post("/api/v1/admin/moderation/REVIEW/{id}/hide", review).with(admin.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\": \" Conține reclame. \"}"))
                .andExpect(status().isNoContent());

        for (Account reporter : List.of(first, second)) {
            JsonNode answer = only(notifications(reporter), "REPORT_RESOLVED");
            assertThat(answer.path("title").asText()).isEqualTo("Răspuns la raportarea ta");
            assertThat(answer.path("body").asText()).contains("a fost ascunsă în urma raportării tale")
                    .endsWith("Mesajul administratorului: „Conține reclame.”.");
            assertThat(answer.path("link").asText()).isEqualTo("/perfumes/" + perfume);
        }
        assertThat(only(about(admin, brand), "CONTENT_REPORTED").path("read").asBoolean()).isTrue();
    }

    @Test
    void keepingAReportedArticleTellsTheReporterItStays() throws Exception {
        Account influencer = accounts.member();
        community.role(influencer.id(), "INFLUENCER");
        String title = "Iarna " + UUID.randomUUID().toString().substring(0, 8);
        long article = article(influencer, title);
        Account reporter = accounts.member();

        report(reporter, "articles", article, null);
        assertThat(only(about(admin, title), "CONTENT_REPORTED").path("title").asText()).isEqualTo("Articol raportat");

        mvc.perform(post("/api/v1/admin/moderation/ARTICLE/{id}/dismiss", article).with(admin.bearer()))
                .andExpect(status().isNoContent());

        JsonNode answer = only(notifications(reporter), "REPORT_RESOLVED");
        assertThat(answer.path("body").asText())
                .isEqualTo("Am verificat articolul „" + title + "” scris de Test și rămâne publicat: "
                        + "nu încalcă regulile comunității.");
        assertThat(answer.path("link").asText()).isEqualTo("/articles/" + article);
    }

    @Test
    void perfumeRequestsReachTheAdminsAndTheAnswerReachesTheMember() throws Exception {
        Account member = accounts.member();
        long approved = request(member, brand, "Rare Oud");
        long rejected = request(member, brand, "Fake Oud");

        JsonNode toAdmin = about(admin, brand + " Rare Oud").get(0);
        assertThat(toAdmin.path("type").asText()).isEqualTo("PERFUME_REQUESTED");
        assertThat(toAdmin.path("body").asText()).isEqualTo("Test a cerut adăugarea parfumului " + brand + " Rare Oud EDP.");
        assertThat(toAdmin.path("link").asText()).isEqualTo("/admin/perfume-requests");

        String body = mvc.perform(post("/api/v1/admin/perfume-requests/{id}/approve", approved).with(admin.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\": \"Adăugat\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long perfumeId = JSON.readTree(body).path("perfumeId").asLong();
        mvc.perform(post("/api/v1/admin/perfume-requests/{id}/reject", rejected).with(admin.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\": \"Nu există.\"}"))
                .andExpect(status().isOk());

        JsonNode yes = only(notifications(member), "PERFUME_REQUEST_APPROVED");
        assertThat(yes.path("body").asText())
                .isEqualTo(brand + " Rare Oud EDP a fost adăugat în catalog. Mulțumim! Mesajul administratorului: „Adăugat”.");
        assertThat(yes.path("link").asText()).isEqualTo("/perfumes/" + perfumeId);
        JsonNode no = only(notifications(member), "PERFUME_REQUEST_REJECTED");
        assertThat(no.path("body").asText()).contains(brand + " Fake Oud EDP a fost respinsă").contains("Nu există.");
        assertThat(no.path("link").asText()).isEqualTo("/perfume-requests");
        assertThat(about(admin, brand + " Rare Oud").get(0).path("read").asBoolean()).isTrue();
    }

    @Test
    void theMonthlyRankingIsReportedToTheAdminsOncePerMonth() throws Exception {
        influencers.run(YearMonth.of(2019, 3));
        influencers.run(YearMonth.of(2019, 3));

        JsonNode toAdmin = only(about(admin, "martie 2019"), "INFLUENCERS_CHOSEN");
        assertThat(toAdmin.path("title").asText()).isEqualTo("Clasamentul lunar a fost calculat");
        assertThat(toAdmin.path("body").asText())
                .isEqualTo("Nimeni nu a strâns puncte în martie 2019, deci nu a fost ales niciun influencer.");
        assertThat(toAdmin.path("link").asText()).isEqualTo("/leaderboard");
    }

    @Test
    void membersReadOnlyTheirOwnNotifications() throws Exception {
        long review = review(accounts.member());
        Account reporter = accounts.member();
        Account other = accounts.member();
        report(reporter, "reviews", review, null);
        long id = only(notifications(reporter), "REPORT_RECEIVED").path("id").asLong();

        mvc.perform(get("/api/v1/notifications/unread-count").with(reporter.bearer()))
                .andExpect(jsonPath("$.count").value(1));
        mvc.perform(post("/api/v1/notifications/{id}/read", id).with(other.bearer())).andExpect(status().isNotFound());
        assertThat(notifications(other)).isEmpty();

        mvc.perform(post("/api/v1/notifications/{id}/read", id).with(reporter.bearer())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/notifications/unread-count").with(reporter.bearer()))
                .andExpect(jsonPath("$.count").value(0));

        report(reporter, "reviews", review(accounts.member()), null);
        mvc.perform(post("/api/v1/notifications/read-all").with(reporter.bearer())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/notifications/unread-count").with(reporter.bearer()))
                .andExpect(jsonPath("$.count").value(0));

        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
    }

    private List<JsonNode> notifications(Account account) throws Exception {
        String body = mvc.perform(get("/api/v1/notifications").param("limit", "100").with(account.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return StreamSupport.stream(JSON.readTree(body).spliterator(), false).toList();
    }

    /** The account's notifications that mention {@code text}: the admin also gets those of the other tests. */
    private List<JsonNode> about(Account account, String text) throws Exception {
        return notifications(account).stream().filter(n -> n.path("body").asText().contains(text)).toList();
    }

    private static JsonNode only(List<JsonNode> notifications, String type) {
        List<JsonNode> ofType = notifications.stream().filter(n -> type.equals(n.path("type").asText())).toList();
        assertThat(ofType).as(type).hasSize(1);
        return ofType.get(0);
    }

    private void report(Account member, String path, long id, String reason) throws Exception {
        mvc.perform(post("/api/v1/{path}/{id}/report", path, id).with(member.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reason == null ? "{}" : "{\"reason\": \"" + reason + "\"}"))
                .andExpect(status().isNoContent());
    }

    private long review(Account author) throws Exception {
        String json = "{\"rating\": 4, \"longevity\": 3, \"seasons\": [], \"body\": \"\"}";
        String body = mvc.perform(multipart("/api/v1/perfumes/{id}/reviews", perfume)
                        .file(new MockMultipartFile("review", "", "application/json",
                                json.getBytes(StandardCharsets.UTF_8)))
                        .with(author.bearer()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).path("review").path("id").asLong();
    }

    private long article(Account author, String title) throws Exception {
        List<Long> perfumes = List.of(perfume, community.perfume(brand, "B"), community.perfume(brand, "C"));
        String json = "{\"kind\": \"SEASON_PICKS\", \"season\": \"WINTER\", \"title\": \"" + title + "\", "
                + "\"body\": \"Text despre parfumuri.\", \"perfumeIds\": " + perfumes + "}";
        String body = mvc.perform(post("/api/v1/articles").with(author.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).path("id").asLong();
    }

    private long request(Account member, String requestBrand, String name) throws Exception {
        String body = mvc.perform(post("/api/v1/perfume-requests").with(member.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\": \"" + requestBrand + "\", \"name\": \"" + name + "\", \"concentration\": \"EDP\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).path("id").asLong();
    }
}
