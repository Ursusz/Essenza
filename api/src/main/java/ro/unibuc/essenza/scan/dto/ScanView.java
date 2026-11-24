package ro.unibuc.essenza.scan.dto;

import java.util.List;
import java.util.UUID;
import ro.unibuc.essenza.scan.domain.ScanStatus;

/** GET /scans/{id}: what the client needs to pick the screen for the current state (design report, Table 8.1). */
public record ScanView(UUID scanId, ScanStatus status, Double topScore, List<String> qualityIssues) {
}
