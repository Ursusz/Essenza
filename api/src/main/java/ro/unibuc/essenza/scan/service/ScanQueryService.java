package ro.unibuc.essenza.scan.service;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.dto.ScanView;
import ro.unibuc.essenza.scan.repository.ScanRepository;

/**
 * GET /scans/{id}, polled by the client every 0.5 s. Anyone who knows the (unguessable) id can read it.
 * A scan still PROCESSING after the timeout is marked ERROR on read (design report, 8.1).
 */
@Service
public class ScanQueryService {

    private final ScanRepository scanRepository;
    private final EssenzaProperties.Scan scanProperties;
    private final Clock clock;

    public ScanQueryService(ScanRepository scanRepository, EssenzaProperties properties, Clock clock) {
        this.scanRepository = scanRepository;
        this.scanProperties = properties.scan();
        this.clock = clock;
    }

    @Transactional
    public ScanView get(UUID scanId) {
        Scan scan = findScan(scanId);
        if (scan.getStatus() == ScanStatus.PROCESSING && isTimedOut(scan)) {
            // Conditional: if the callback arrived meanwhile, its result wins.
            scanRepository.markError(scanId);
            scan = findScan(scanId);
        }
        return new ScanView(scan.getId(), scan.getStatus(), scan.getTopScore(), scan.getQualityIssues());
    }

    private boolean isTimedOut(Scan scan) {
        return scan.getCreatedAt().plus(scanProperties.processingTimeout()).isBefore(clock.instant());
    }

    private Scan findScan(UUID scanId) {
        return scanRepository.findById(scanId).orElseThrow(() -> new NotFoundException("Scanarea", scanId));
    }
}
