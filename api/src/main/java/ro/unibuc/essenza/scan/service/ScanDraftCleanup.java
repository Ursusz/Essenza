package ro.unibuc.essenza.scan.service;

import java.time.Clock;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ro.unibuc.essenza.common.config.EssenzaProperties;

/** Every 10 minutes: deletes the drafts older than essenza.scan.draft-ttl-minutes, with their photos. */
@Component
public class ScanDraftCleanup {

    private static final Logger log = LoggerFactory.getLogger(ScanDraftCleanup.class);

    private final ScanUploadService uploadService;
    private final EssenzaProperties.Scan scanProperties;
    private final Clock clock;

    public ScanDraftCleanup(ScanUploadService uploadService, EssenzaProperties properties, Clock clock) {
        this.uploadService = uploadService;
        this.scanProperties = properties.scan();
        this.clock = clock;
    }

    @Scheduled(initialDelay = 10, fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
    public void deleteAbandonedDrafts() {
        int deleted = uploadService.deleteDraftsCreatedBefore(clock.instant().minus(scanProperties.draftTtl()));
        if (deleted > 0) {
            log.info("Deleted {} abandoned draft scans", deleted);
        }
    }
}
