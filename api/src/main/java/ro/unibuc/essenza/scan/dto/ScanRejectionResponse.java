package ro.unibuc.essenza.scan.dto;

import java.util.UUID;
import ro.unibuc.essenza.scan.domain.ScanStatus;

public record ScanRejectionResponse(UUID scanId, ScanStatus status) {
}
