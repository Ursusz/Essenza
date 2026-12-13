package ro.unibuc.essenza.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import ro.unibuc.essenza.common.config.EssenzaProperties;

class JwtServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");

    @Test
    void acceptsATokenBeforeItExpires() {
        String token = service("a".repeat(32), NOW).issue(7L);

        assertThat(service("a".repeat(32), NOW.plus(Duration.ofHours(11))).verify(token)).contains(7L);
    }

    @Test
    void rejectsAnExpiredToken() {
        String token = service("a".repeat(32), NOW).issue(7L);

        assertThat(service("a".repeat(32), NOW.plus(Duration.ofHours(13))).verify(token)).isEmpty();
    }

    @Test
    void rejectsATokenSignedWithAnotherSecret() {
        String token = service("b".repeat(32), NOW).issue(7L);

        assertThat(service("a".repeat(32), NOW).verify(token)).isEmpty();
    }

    @Test
    void rejectsGarbage() {
        assertThat(service("a".repeat(32), NOW).verify("not-a-token")).isEmpty();
    }

    private static JwtService service(String secret, Instant now) {
        EssenzaProperties properties = new EssenzaProperties(
                ZoneId.of("Europe/Bucharest"),
                new EssenzaProperties.Security(secret, Duration.ofHours(12), "internal"),
                null, null);
        return new JwtService(properties, Clock.fixed(now, ZoneOffset.UTC));
    }
}
