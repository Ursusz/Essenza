package ro.unibuc.essenza.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Creates real accounts through POST /auth/register and signs requests with their JWT. */
public final class Accounts {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final MockMvc mvc;

    public Accounts(MockMvc mvc) {
        this.mvc = mvc;
    }

    public record Account(long id, String email, String token) {

        public RequestPostProcessor bearer() {
            return request -> {
                request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
                return request;
            };
        }
    }

    public Account member() throws Exception {
        return register("member-" + UUID.randomUUID() + "@example.com");
    }

    /** The admin account is shared by all tests (same database), so it is created once and then logged in. */
    public Account admin(String email) throws Exception {
        JsonNode body = call("/api/v1/auth/register", email);
        if ("EMAIL_TAKEN".equals(body.path("code").asText())) {
            body = call("/api/v1/auth/login", email);
        }
        return account(email, body);
    }

    public Account register(String email) throws Exception {
        return account(email, call("/api/v1/auth/register", email));
    }

    private JsonNode call(String path, String email) throws Exception {
        MockHttpServletRequestBuilder request = post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + email + "\", \"password\": \"parola-sigura\", \"displayName\": \"Test\"}");
        return JSON.readTree(mvc.perform(request).andReturn().getResponse().getContentAsString());
    }

    private static Account account(String email, JsonNode body) {
        if (!body.hasNonNull("token")) {
            throw new IllegalStateException("Authentication failed: " + body);
        }
        return new Account(body.path("user").path("id").asLong(), email, body.path("token").asText());
    }
}
