package ro.unibuc.essenza.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.auth.service.JwtService;
import ro.unibuc.essenza.support.Accounts;
import ro.unibuc.essenza.support.Accounts.Account;

/** Register, login and JWT (design report, 7.2 and 8.5; component Implementare 5). */
class AuthIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtService jwtService;

    private Accounts accounts;

    @BeforeEach
    void setUp() {
        accounts = new Accounts(mvc);
    }

    @Test
    void registerReturnsATokenAndTheMemberAccount() throws Exception {
        String email = "ana-" + UUID.randomUUID() + "@example.com";

        auth("register", "{\"email\": \"  " + email.toUpperCase() + " \", \"password\": \"parola-sigura\", "
                + "\"displayName\": \" Ana \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.displayName").value("Ana"))
                .andExpect(jsonPath("$.user.role").value("MEMBER"))
                .andExpect(jsonPath("$.user.xpTotal").value(0));
    }

    @Test
    void passwordIsStoredAsBcryptHash() throws Exception {
        Account account = accounts.member();

        String hash = jdbc.queryForObject("select password_hash from app_user where id = ?", String.class, account.id());
        assertThat(hash).startsWith("$2").doesNotContain("parola-sigura");
    }

    @Test
    void emailIsUniqueIgnoringCase() throws Exception {
        Account account = accounts.member();

        auth("register", "{\"email\": \"" + account.email().toUpperCase() + "\", \"password\": \"alta-parola\", "
                + "\"displayName\": \"Alt\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void invalidRegistrationListsTheFields() throws Exception {
        auth("register", "{\"email\": \"nu-e-email\", \"password\": \"scurt\", \"displayName\": \"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.displayName").exists());
    }

    @Test
    void loginWithTheRightPassword() throws Exception {
        Account account = accounts.member();

        auth("login", "{\"email\": \"" + account.email().toUpperCase() + "\", \"password\": \"parola-sigura\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(account.id()));
    }

    @Test
    void loginWithAWrongPasswordOrUnknownEmailIsUnauthorized() throws Exception {
        Account account = accounts.member();

        auth("login", "{\"email\": \"" + account.email() + "\", \"password\": \"gresita\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        auth("login", "{\"email\": \"nimeni-" + UUID.randomUUID() + "@example.com\", \"password\": \"parola-sigura\"}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meNeedsAValidToken() throws Exception {
        Account account = accounts.member();

        mvc.perform(get("/api/v1/auth/me").with(account.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(account.id()));
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer nu.e.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        Account account = accounts.member();
        String[] parts = account.token().split("\\.");
        String forged = parts[0] + "." + parts[1] + ".semnatura-falsa";

        mvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenOfADeletedAccountIsRejected() throws Exception {
        Account account = accounts.member();
        jdbc.update("delete from app_user where id = ?", account.id());

        mvc.perform(get("/api/v1/auth/me").with(account.bearer())).andExpect(status().isUnauthorized());
    }

    @Test
    void publicEndpointsStillWorkWithABadToken() throws Exception {
        // An expired session must not block a visitor flow such as scanning.
        mvc.perform(post("/api/v1/scans/" + UUID.randomUUID() + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer expirat"))
                .andExpect(status().isNotFound());
    }

    @Test
    void configuredAdminEmailGetsTheAdminRole() throws Exception {
        Account admin = accounts.admin(ADMIN_EMAIL);

        mvc.perform(get("/api/v1/auth/me").with(admin.bearer()))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void roleChangesApplyWithoutANewToken() throws Exception {
        Account account = accounts.member();
        jdbc.update("update app_user set role = 'INFLUENCER' where id = ?", account.id());

        mvc.perform(get("/api/v1/auth/me").with(account.bearer()))
                .andExpect(jsonPath("$.role").value("INFLUENCER"));
    }

    @Test
    void issuedTokenCarriesTheUserId() {
        assertThat(jwtService.verify(jwtService.issue(42L))).contains(42L);
    }

    private ResultActions auth(String action, String json) throws Exception {
        return mvc.perform(post("/api/v1/auth/" + action).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
