package ro.unibuc.essenza.scan.dto;

import java.util.UUID;
import ro.unibuc.essenza.scan.domain.ScanStatus;

/** Body of POST /scans (DRAFT) and POST /scans/{id}/submit (PROCESSING), then the client polls GET /scans/{scanId}. */
public record ScanCreatedResponse(UUID scanId, ScanStatus status) {
}
