package ro.unibuc.essenza.scan.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.scan.domain.ScanStatus;

class RecognitionPolicyTest {

    // tau_high = 0.85, tau_low = 0.60, delta = 0.05 (design report, Table 3.1)
    private final RecognitionPolicy policy = new RecognitionPolicy(new EssenzaProperties(
            ZoneId.of("Europe/Bucharest"),
            new EssenzaProperties.Security("x".repeat(32), Duration.ofHours(1), "internal"),
            null,
            new EssenzaProperties.Scan(20, 0.85, 0.60, 0.05, 30, 1024, 30)));

    @ParameterizedTest(name = "s1={0}, s2={1} -> {2}")
    @CsvSource({
            "0.95, 0.50, MATCHED",
            "0.85, 0.80, MATCHED",      // both bounds inclusive
            "0.90, 0.00, MATCHED",      // no other perfume in the catalog
            "0.95, 0.93, AMBIGUOUS",    // flanker / EDT vs EDP: gap below delta
            "0.84, 0.10, AMBIGUOUS",    // below tau_high
            "0.60, 0.10, AMBIGUOUS",
            "0.59, 0.10, NOT_FOUND",
            "0.00, 0.00, NOT_FOUND"     // empty catalog
    })
    void decidesByThresholds(double s1, double s2, ScanStatus expected) {
        assertThat(policy.decide(s1, s2)).isEqualTo(expected);
    }
}
