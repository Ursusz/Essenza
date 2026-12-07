package ro.unibuc.essenza.scan.dto;

import java.util.UUID;
import ro.unibuc.essenza.scan.domain.ScanStatus;

// TODO SPRINT 4-5: add level, new badges and completed quests (design report, 8.6).
public record ScanConfirmationResponse(UUID scanId, ScanStatus status, long perfumeId, int xpAwarded) {
}
