package ro.unibuc.essenza.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.support.Accounts;
import ro.unibuc.essenza.support.Accounts.Account;
import ro.unibuc.essenza.support.ScanFixture;

/** A perfume the scan didn't recognize: the member asks for it, an admin approves or rejects. */
class PerfumeRequestIntegrationTest extends IntegrationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private Account member;
    private Account admin;

    @BeforeEach
    void setUp() throws Exception {
        Accounts accounts = new Accounts(mvc);
        member = accounts.member();
        admin = accounts.admin(ADMIN_EMAIL);
    }

    @Test
    void memberRequestsAPerfumeFromAnUnrecognizedScan() throws Exception {
        UUID scanId = new ScanFixture(jdbc).withResult(ScanStatus.NOT_FOUND, member.id(), null);

        submit(member, "{\"scanId\": \"" + scanId + "\", \"brand\": \" Maison X \", \"name\": \"Rare Oud\", "
                + "\"concentration\": \"EDP\", \"note\": \"cutie neagră\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.brand").value("Maison X"))
                .andExpect(jsonPath("$.scanId").value(scanId.toString()));

        mvc.perform(get("/api/v1/perfume-requests/mine").with(member.bearer()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Rare Oud"));
    }

    @Test
    void approvalAddsThePerfumeToTheCatalog() throws Exception {
        long requestId = newRequest(member, "Maison " + UUID.randomUUID(), "Rare Oud");

        String body = review(admin, requestId, "approve", "{\"name\": \"Rare Oud Intense\", \"comment\": \"Adăugat\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.name").value("Rare Oud Intense"))
                .andExpect(jsonPath("$.perfumeId").isNumber())
                .andReturn().getResponse().getContentAsString();

        long perfumeId = JSON.readTree(body).path("perfumeId").asLong();
        Map<String, Object> perfume = jdbc.queryForMap(
                "select p.name, p.status, b.name as brand from perfume p join brand b on b.id = p.brand_id where p.id = ?",
                perfumeId);
        assertThat(perfume).containsEntry("name", "Rare Oud Intense").containsEntry("status", "APPROVED");
        mvc.perform(get("/api/v1/perfume-requests/mine").with(member.bearer()))
                .andExpect(jsonPath("$[0].status").value("APPROVED"))
                .andExpect(jsonPath("$[0].adminComment").value("Adăugat"));
    }

    @Test
    void approvalReusesAnExistingBrandIgnoringCase() throws Exception {
        String brand = "Brand " + UUID.randomUUID();
        Long brandId = jdbc.queryForObject("insert into brand (name) values (?) returning id", Long.class, brand);
        long requestId = newRequest(member, brand.toUpperCase(), "Nou");

        String body = review(admin, requestId, "approve", "{}").andReturn().getResponse().getContentAsString();

        long perfumeId = JSON.readTree(body).path("perfumeId").asLong();
        assertThat(jdbc.queryForObject("select brand_id from perfume where id = ?", Long.class, perfumeId))
                .isEqualTo(brandId);
    }

    @Test
    void rejectionNeedsAReasonShownToTheMember() throws Exception {
        long requestId = newRequest(member, "Brand", "Duplicat");

        review(admin, requestId, "reject", "{}").andExpect(status().isBadRequest());
        review(admin, requestId, "reject", "{\"comment\": \"Există deja în catalog\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mvc.perform(get("/api/v1/perfume-requests/mine").with(member.bearer()))
                .andExpect(jsonPath("$[0].adminComment").value("Există deja în catalog"));
    }

    @Test
    void aRequestIsReviewedOnlyOnce() throws Exception {
        long requestId = newRequest(member, "Brand " + UUID.randomUUID(), "O dată");
        review(admin, requestId, "approve", "{}").andExpect(status().isOk());

        review(admin, requestId, "approve", "{}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REQUEST_ALREADY_REVIEWED"));
        review(admin, requestId, "reject", "{\"comment\": \"nu\"}").andExpect(status().isConflict());
    }

    @Test
    void adminListsPendingRequestsWithTheRequester() throws Exception {
        long requestId = newRequest(member, "Brand", "În așteptare " + UUID.randomUUID());

        String body = mvc.perform(get("/api/v1/admin/perfume-requests").with(admin.bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(JSON.readTree(body).findValues("id").stream().map(n -> n.asLong())).contains(requestId);
        assertThat(body).contains("\"requester\":\"Test\"");
    }

    @Test
    void onlyAdminsReview() throws Exception {
        long requestId = newRequest(member, "Brand", "Interzis");

        mvc.perform(get("/api/v1/admin/perfume-requests").with(member.bearer())).andExpect(status().isForbidden());
        review(member, requestId, "approve", "{}").andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/perfume-requests")).andExpect(status().isUnauthorized());
    }

    @Test
    void visitorsMustSignInToRequest() throws Exception {
        mvc.perform(post("/api/v1/perfume-requests").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\": \"B\", \"name\": \"N\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validatesTheRequest() throws Exception {
        submit(member, "{\"brand\": \"\", \"name\": \"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.brand").exists())
                .andExpect(jsonPath("$.errors.name").exists());
        submit(member, "{\"scanId\": \"" + UUID.randomUUID() + "\", \"brand\": \"B\", \"name\": \"N\"}")
                .andExpect(status().isNotFound());
        // A draft was never analysed, so nothing can be "not found" by it.
        UUID draft = new ScanFixture(jdbc).draft(member.id());
        submit(member, "{\"scanId\": \"" + draft + "\", \"brand\": \"B\", \"name\": \"N\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void limitsPendingRequestsPerMember() throws Exception {
        Account busy = new Accounts(mvc).member();
        for (int i = 0; i < 10; i++) {
            newRequest(busy, "Brand", "Parfum " + i);
        }

        submit(busy, "{\"brand\": \"Brand\", \"name\": \"Al unsprezecelea\"}")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_PENDING_REQUESTS"));
    }

    private long newRequest(Account account, String brand, String name) throws Exception {
        String body = submit(account, "{\"brand\": \"" + brand + "\", \"name\": \"" + name + "\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).path("id").asLong();
    }

    private ResultActions submit(Account account, String json) throws Exception {
        return mvc.perform(post("/api/v1/perfume-requests").with(account.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions review(Account account, long requestId, String action, String json) throws Exception {
        return mvc.perform(post("/api/v1/admin/perfume-requests/" + requestId + "/" + action).with(account.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
