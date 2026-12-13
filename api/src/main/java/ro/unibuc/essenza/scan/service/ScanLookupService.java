package ro.unibuc.essenza.scan.service;

import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.repository.ScanRepository;

/** Read access to scans for other modules (design report, 7.3). */
@Service
public class ScanLookupService {

    private final ScanRepository scans;

    public ScanLookupService(ScanRepository scans) {
        this.scans = scans;
    }

    @Transactional(readOnly = true)
    public boolean exists(UUID scanId) {
        return scans.existsById(scanId);
    }

    /** The "from shelf to review" condition: the member confirmed this perfume by a scan since {@code since}. */
    @Transactional(readOnly = true)
    public boolean confirmedSince(long userId, long perfumeId, Instant since) {
        return scans.existsByUserIdAndMatchedPerfumeIdAndStatusAndConfirmedAtGreaterThanEqual(
                userId, perfumeId, ScanStatus.CONFIRMED, since);
    }
}
