package ro.unibuc.essenza.scan.domain;

public enum ScanStatus {
    PROCESSING,
    REJECTED_QUALITY,
    MATCHED,
    AMBIGUOUS,
    NOT_FOUND,
    CONFIRMED,
    ERROR
}
