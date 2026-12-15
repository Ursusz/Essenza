package ro.unibuc.essenza.scan.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.gamification.domain.BadgeMetric;
import ro.unibuc.essenza.gamification.domain.XpType;
import ro.unibuc.essenza.gamification.dto.RewardSummary;
import ro.unibuc.essenza.gamification.service.GamificationService;
import ro.unibuc.essenza.gamification.service.HuntService;
import ro.unibuc.essenza.gamification.service.ScentService;
import ro.unibuc.essenza.gamification.service.Rewards;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.dto.ScanConfirmationResponse;
import ro.unibuc.essenza.scan.dto.ScanRejectionResponse;
import ro.unibuc.essenza.scan.repository.ScanCandidateRepository;
import ro.unibuc.essenza.scan.repository.ScanRepository;

/** The user's answer to a recognition result (design report, 8.5 and 8.6). */
@Service
public class ScanResultService {

    private final ScanRepository scanRepository;
    private final ScanCandidateRepository candidateRepository;
    private final CurrentUser currentUser;
    private final GamificationService gamification;
    private final ScentService scent;
    private final HuntService hunt;
    private final Clock clock;

    public ScanResultService(ScanRepository scanRepository, ScanCandidateRepository candidateRepository,
                             CurrentUser currentUser, GamificationService gamification, ScentService scent,
                             HuntService hunt, Clock clock) {
        this.scent = scent;
        this.hunt = hunt;
        this.scanRepository = scanRepository;
        this.candidateRepository = candidateRepository;
        this.currentUser = currentUser;
        this.gamification = gamification;
        this.clock = clock;
    }

    @Transactional
    public ScanConfirmationResponse confirm(UUID scanId, Long chosenPerfumeId) {
        Scan scan = findOwnedScan(scanId);

        if (scan.getStatus() == ScanStatus.CONFIRMED) {
            return alreadyConfirmed(scan, chosenPerfumeId);
        }
        if (scan.getStatus() != ScanStatus.MATCHED && scan.getStatus() != ScanStatus.AMBIGUOUS) {
            throw invalidState(scan);
        }

        long perfumeId = resolvePerfume(scan, chosenPerfumeId);
        Instant confirmedAt = clock.instant();
        if (scanRepository.confirm(scanId, perfumeId, confirmedAt) == 0) {
            // Another request changed the scan between our read and the update.
            return alreadyConfirmed(findScan(scanId), perfumeId);
        }
        Long userId = scan.getUserId();
        if (userId == null) {
            // Anonymous scans earn nothing, even when a member confirms them (design report 3.5, step 1).
            return ScanConfirmationResponse.of(scanId, perfumeId, RewardSummary.none());
        }
        // Once per perfume and day, at most 5 a day; the scan badges are evaluated even when that gives 0 XP.
        Rewards rewards = new Rewards();
        gamification.award(rewards, userId, XpType.SCAN_CONFIRM, GamificationService.REF_PERFUME, perfumeId,
                confirmedAt);
        scent.discover(rewards, userId, perfumeId, confirmedAt);
        hunt.onScan(rewards, userId, perfumeId, confirmedAt);
        gamification.evaluateBadges(rewards, userId, BadgeMetric.SCAN);
        return ScanConfirmationResponse.of(scanId, perfumeId, gamification.summary(rewards, userId));
    }

    @Transactional
    public ScanRejectionResponse reject(UUID scanId) {
        Scan scan = findOwnedScan(scanId);
        ScanStatus next = switch (scan.getStatus()) {
            case MATCHED -> ScanStatus.AMBIGUOUS;    // "Nu este acesta"
            case AMBIGUOUS -> ScanStatus.NOT_FOUND;  // "Niciunul dintre aceștia"
            default -> throw invalidState(scan);
        };
        if (scanRepository.reject(scanId, scan.getStatus(), next) == 0) {
            throw invalidState(findScan(scanId));
        }
        return new ScanRejectionResponse(scanId, next);
    }

    private long resolvePerfume(Scan scan, Long chosenPerfumeId) {
        if (chosenPerfumeId == null) {
            if (scan.getStatus() == ScanStatus.MATCHED) {
                return scan.getMatchedPerfumeId();
            }
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "CANDIDATE_REQUIRED",
                    "Alege unul dintre candidații scanării.");
        }
        if (!candidateRepository.existsByScanIdAndPerfumeId(scan.getId(), chosenPerfumeId)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NOT_A_CANDIDATE",
                    "Parfumul ales nu este unul dintre candidații scanării.");
        }
        return chosenPerfumeId;
    }

    // Repeating a confirmation with the same perfume is a no-op (200, 0 XP); anything else is a conflict.
    private ScanConfirmationResponse alreadyConfirmed(Scan scan, Long perfumeId) {
        boolean samePerfume = perfumeId == null || Objects.equals(perfumeId, scan.getMatchedPerfumeId());
        if (scan.getStatus() != ScanStatus.CONFIRMED || !samePerfume) {
            throw invalidState(scan);
        }
        return ScanConfirmationResponse.of(scan.getId(), scan.getMatchedPerfumeId(), RewardSummary.none());
    }

    private Scan findOwnedScan(UUID scanId) {
        Scan scan = findScan(scanId);
        // Anonymous scans can be answered by anyone who knows the id; member scans only by their owner.
        if (scan.getUserId() != null && currentUser.id().filter(scan.getUserId()::equals).isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "SCAN_NOT_OWNED", "Scanarea aparține altui utilizator.");
        }
        return scan;
    }

    private Scan findScan(UUID scanId) {
        return scanRepository.findById(scanId).orElseThrow(() -> new NotFoundException("Scanarea", scanId));
    }

    private static ApiException invalidState(Scan scan) {
        return new ApiException(HttpStatus.CONFLICT, "INVALID_SCAN_STATE",
                "Operația nu este permisă în starea " + scan.getStatus() + ".");
    }
}
