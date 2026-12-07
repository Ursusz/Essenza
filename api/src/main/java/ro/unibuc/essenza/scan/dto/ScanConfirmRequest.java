package ro.unibuc.essenza.scan.dto;

/** @param perfumeId the chosen candidate; required for AMBIGUOUS, optional for MATCHED */
public record ScanConfirmRequest(Long perfumeId) {
}
