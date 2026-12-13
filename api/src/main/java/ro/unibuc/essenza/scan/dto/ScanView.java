package ro.unibuc.essenza.scan.dto;

import java.util.List;
import java.util.UUID;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.scan.domain.ScanStatus;

/**
 * GET /scans/{id}: what the client needs to pick the screen for the current state (design report, Table 8.1).
 *
 * @param perfume    the recognised perfume (MATCHED) or the confirmed one (CONFIRMED), otherwise null
 * @param candidates the saved top three, only while the user has to choose (AMBIGUOUS)
 */
public record ScanView(UUID scanId, ScanStatus status, Double topScore, List<String> qualityIssues,
                       PerfumeSummary perfume, List<Candidate> candidates) {

    /** @param similarity cosine similarity in [0, 1]; shown as a percentage, not a probability */
    public record Candidate(int rank, double similarity, PerfumeSummary perfume) {
    }
}
