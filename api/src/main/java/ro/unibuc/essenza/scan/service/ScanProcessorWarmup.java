package ro.unibuc.essenza.scan.service;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ro.unibuc.essenza.common.config.WarmupProperties;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;

/**
 * Invokes scan-processor once when the API is ready, so the container and the model are loaded
 * before the first real scan (design report, 8.1: NF-Q01 holds with a warm function).
 * The function answers {@code {"warmup": true}} without reading S3 or calling back.
 * Failures are only logged: the API works without it, the first scan is just slower.
 */
@Component
public class ScanProcessorWarmup {

    static final String PAYLOAD = "{\"warmup\": true}";
    // On a fresh `docker compose up` the init container may not have created the function yet.
    private static final int ATTEMPTS = 6;
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    private static final Logger log = LoggerFactory.getLogger(ScanProcessorWarmup.class);

    private final LambdaClient lambda;
    private final WarmupProperties properties;

    public ScanProcessorWarmup(LambdaClient lambda, WarmupProperties properties) {
        this.lambda = lambda;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (properties.enabled()) {
            // Off the startup thread: Floci may still be starting the function's container.
            Thread.ofVirtual().name("scan-processor-warmup").start(() -> warmUp(ATTEMPTS, RETRY_DELAY));
        }
    }

    boolean warmUp(int attempts, Duration delay) {
        for (int attempt = 1; attempt <= attempts; attempt++) {
            if (warmUp()) {
                return true;
            }
            if (attempt < attempts) {
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }

    boolean warmUp() {
        try {
            InvokeResponse response = lambda.invoke(b -> b
                    .functionName(properties.functionName())
                    .invocationType(InvocationType.EVENT)
                    .payload(SdkBytes.fromUtf8String(PAYLOAD)));
            log.info("Warm-up of {} sent (status {})", properties.functionName(), response.statusCode());
            return true;
        } catch (SdkException e) {
            log.warn("Warm-up of {} failed, the first scan will be slower: {}",
                    properties.functionName(), e.getMessage());
            return false;
        }
    }
}
