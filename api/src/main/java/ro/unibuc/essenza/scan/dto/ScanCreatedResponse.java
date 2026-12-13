package ro.unibuc.essenza.scan.dto;

import java.util.UUID;
import ro.unibuc.essenza.scan.domain.ScanStatus;

/** 202 body of POST /scans; the client then polls GET /scans/{scanId}. */
public record ScanCreatedResponse(UUID scanId, ScanStatus status) {
}
