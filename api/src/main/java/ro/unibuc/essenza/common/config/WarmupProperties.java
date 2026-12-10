package ro.unibuc.essenza.common.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** essenza.warmup.*: the warm-up call of the scan-processor function at startup. */
@Validated
@ConfigurationProperties(prefix = "essenza.warmup")
public record WarmupProperties(boolean enabled, @NotBlank String functionName) {
}
