package ro.unibuc.essenza;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.utility.DockerImageName;

/**
 * Full API against real PostgreSQL + pgvector and Floci. Containers are started once and shared
 * by all test classes (so the cached Spring context stays valid). Skipped when Docker is missing.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
public abstract class IntegrationTest {

    protected static final String INTERNAL_SECRET = "test-internal-secret";
    protected static final String BUCKET = "essenza-images-test";
    protected static final String ADMIN_EMAIL = "admin@essenza.test";

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"));

    static final GenericContainer<?> FLOCI = new GenericContainer<>(DockerImageName.parse("floci/floci:latest"))
            .withExposedPorts(4566)
            .waitingFor(Wait.forHttp("/_floci/health").forStatusCode(200));

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        Startables.deepStart(POSTGRES, FLOCI).join();
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("essenza.aws.endpoint",
                () -> "http://" + FLOCI.getHost() + ":" + FLOCI.getMappedPort(4566));
        registry.add("essenza.aws.bucket", () -> BUCKET);
        registry.add("essenza.security.internal-secret", () -> INTERNAL_SECRET);
        // No scan-processor function exists in the test Floci.
        registry.add("essenza.warmup.enabled", () -> false);
        registry.add("essenza.admin.emails", () -> ADMIN_EMAIL);
    }
}
