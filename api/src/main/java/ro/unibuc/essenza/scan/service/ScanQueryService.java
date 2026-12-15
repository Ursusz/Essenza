package ro.unibuc.essenza.scan.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeLookupService;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanCandidate;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.dto.ScanView;
import ro.unibuc.essenza.scan.repository.ScanCandidateRepository;
import ro.unibuc.essenza.scan.repository.ScanRepository;

/**
 * GET /scans/{id}, polled by the client every 0.5 s. Anyone who knows the (unguessable) id can read it.
 * A scan still PROCESSING after the timeout is marked ERROR on read (design report, 8.1).
 */
@Service
public class ScanQueryService {

    private final ScanRepository scanRepository;
    private final ScanCandidateRepository candidateRepository;
    private final PerfumeLookupService perfumes;
    private final EssenzaProperties.Scan scanProperties;
    private final Clock clock;

    public ScanQueryService(ScanRepository scanRepository, ScanCandidateRepository candidateRepository,
                            PerfumeLookupService perfumes, EssenzaProperties properties, Clock clock) {
        this.scanRepository = scanRepository;
        this.candidateRepository = candidateRepository;
        this.perfumes = perfumes;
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
        return toView(scan);
    }

    private ScanView toView(Scan scan) {
        List<ScanCandidate> candidates = scan.getStatus() == ScanStatus.AMBIGUOUS
                ? candidateRepository.findByScanIdOrderByRank(scan.getId())
                : List.of();
        Long perfumeId = scan.getStatus() == ScanStatus.MATCHED || scan.getStatus() == ScanStatus.CONFIRMED
                ? scan.getMatchedPerfumeId()
                : null;

        List<Long> ids = new ArrayList<>(candidates.stream().map(ScanCandidate::getPerfumeId).toList());
        if (perfumeId != null) {
            ids.add(perfumeId);
        }
        Map<Long, PerfumeSummary> summaries = perfumes.summaries(ids);

        List<ScanView.Candidate> candidateViews = candidates.stream()
                .map(c -> new ScanView.Candidate(c.getRank(), c.getSimilarity(), summaries.get(c.getPerfumeId())))
                .toList();
        return new ScanView(scan.getId(), scan.getStatus(), scan.getTopScore(), scan.getQualityIssues(),
                perfumeId == null ? null : summaries.get(perfumeId), candidateViews);
    }

    // Counted from the moment the photo was sent: the user may look at the draft for a while first.
    private boolean isTimedOut(Scan scan) {
        Instant since = scan.getSubmittedAt() != null ? scan.getSubmittedAt() : scan.getCreatedAt();
        return since.plus(scanProperties.processingTimeout()).isBefore(clock.instant());
    }

    private Scan findScan(UUID scanId) {
        return scanRepository.findById(scanId).orElseThrow(() -> new NotFoundException("Scanarea", scanId));
    }
}
