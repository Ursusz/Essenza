package ro.unibuc.essenza.scan.domain;

public enum ScanStatus {
    DRAFT,
    PROCESSING,
    REJECTED_QUALITY,
    MATCHED,
    AMBIGUOUS,
    NOT_FOUND,
    CONFIRMED,
    ERROR
}
