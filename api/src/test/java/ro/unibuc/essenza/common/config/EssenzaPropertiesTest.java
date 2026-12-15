package ro.unibuc.essenza.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class EssenzaPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ConfigurationPropertiesAutoConfiguration.class, ValidationAutoConfiguration.class))
            .withUserConfiguration(PropertiesConfig.class)
            .withPropertyValues(
                    "essenza.timezone=Europe/Bucharest",
                    "essenza.security.jwt-secret=0123456789abcdef0123456789abcdef",
                    "essenza.security.jwt-ttl=PT12H",
                    "essenza.security.internal-secret=internal",
                    "essenza.aws.endpoint=http://floci:4566",
                    "essenza.aws.region=eu-central-1",
                    "essenza.aws.access-key-id=test",
                    "essenza.aws.secret-access-key=test",
                    "essenza.aws.bucket=essenza-images",
                    "essenza.scan.neighbours=20",
                    "essenza.scan.tau-high=0.85",
                    "essenza.scan.tau-low=0.60",
                    "essenza.scan.delta=0.05",
                    "essenza.scan.processing-timeout-seconds=30",
                    "essenza.scan.embedding-dimensions=1024",
                    "essenza.scan.draft-ttl-minutes=30");

    @Test
    void bindsInitialRecognitionParameters() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            EssenzaProperties properties = context.getBean(EssenzaProperties.class);
            assertThat(properties.scan().tauHigh()).isEqualTo(0.85);
            assertThat(properties.scan().tauLow()).isEqualTo(0.60);
            assertThat(properties.scan().delta()).isEqualTo(0.05);
            assertThat(properties.scan().neighbours()).isEqualTo(20);
            assertThat(properties.scan().processingTimeout()).hasSeconds(30);
            assertThat(properties.scan().draftTtl()).hasMinutes(30);
            assertThat(properties.timezone().getId()).isEqualTo("Europe/Bucharest");
        });
    }

    @Test
    void rejectsTauLowAboveTauHigh() {
        runner.withPropertyValues("essenza.scan.tau-low=0.9").run(context -> assertThat(context).hasFailed());
    }

    @Test
    void rejectsThresholdOutsideUnitInterval() {
        runner.withPropertyValues("essenza.scan.tau-high=1.5").run(context -> assertThat(context).hasFailed());
    }

    @Test
    void rejectsShortJwtSecret() {
        runner.withPropertyValues("essenza.security.jwt-secret=short").run(context -> assertThat(context).hasFailed());
    }

    @Test
    void doesNotPrintSecrets() {
        runner.run(context -> assertThat(context.getBean(EssenzaProperties.class).toString())
                .doesNotContain("0123456789abcdef").doesNotContain("=internal"));
    }

    @Configuration
    @EnableConfigurationProperties(EssenzaProperties.class)
    static class PropertiesConfig {
    }
}
