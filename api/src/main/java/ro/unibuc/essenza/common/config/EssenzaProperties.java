package ro.unibuc.essenza.common.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "essenza")
public record EssenzaProperties(
        @NotNull ZoneId timezone,
        @Valid @NotNull Security security,
        @Valid @NotNull Aws aws,
        @Valid @NotNull Scan scan) {

    public record Security(
            @NotBlank @Size(min = 32, message = "must be at least 32 characters (HMAC-SHA256)")
            String jwtSecret,
            @NotNull Duration jwtTtl,
            @NotBlank String internalSecret) {

        // Keep secrets out of logs and actuator-style dumps.
        @Override
        public String toString() {
            return "Security[jwtSecret=***, jwtTtl=" + jwtTtl + ", internalSecret=***]";
        }
    }

    public record Aws(
            @NotNull URI endpoint,
            @NotBlank String region,
            @NotBlank String accessKeyId,
            @NotBlank String secretAccessKey,
            @NotBlank String bucket) {

        @Override
        public String toString() {
            return "Aws[endpoint=" + endpoint + ", region=" + region + ", bucket=" + bucket + "]";
        }
    }

    public record Scan(
            @Min(1) int neighbours,
            @DecimalMin("0.0") @DecimalMax("1.0") double tauHigh,
            @DecimalMin("0.0") @DecimalMax("1.0") double tauLow,
            @DecimalMin("0.0") @DecimalMax("1.0") double delta,
            @Min(1) int processingTimeoutSeconds,
            @Min(1) int embeddingDimensions,
            @Min(1) int draftTtlMinutes) {

        @AssertTrue(message = "tau-low must not exceed tau-high")
        public boolean isThresholdOrderValid() {
            return tauLow <= tauHigh;
        }

        public Duration processingTimeout() {
            return Duration.ofSeconds(processingTimeoutSeconds);
        }

        public Duration draftTtl() {
            return Duration.ofMinutes(draftTtlMinutes);
        }
    }
}
