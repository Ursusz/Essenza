package ro.unibuc.essenza.common.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.IntegrationTest;

@Import(ApiPathPrefixIntegrationTest.PingController.class)
class ApiPathPrefixIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void publicControllerIsServedUnderApiV1() throws Exception {
        mvc.perform(get("/api/v1/ping"))
                .andExpect(status().isOk())
                .andExpect(content().string("pong"));
    }

    @Test
    void publicControllerIsNotServedWithoutPrefix() throws Exception {
        mvc.perform(get("/ping")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownPublicPathIsNotFoundAsProblemJson() throws Exception {
        mvc.perform(get("/api/v1/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    // @TestComponent keeps this probe out of component scanning for the other tests.
    @TestComponent
    @RestController
    @RequestMapping("/ping")
    static class PingController {

        @GetMapping
        String ping() {
            return "pong";
        }
    }
}
