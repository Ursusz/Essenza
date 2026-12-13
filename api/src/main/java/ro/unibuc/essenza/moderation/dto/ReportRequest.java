package ro.unibuc.essenza.moderation.dto;

import jakarta.validation.constraints.Size;

public record ReportRequest(@Size(max = 300, message = "Motivul are cel mult 300 de caractere.") String reason) {

    public String trimmedReason() {
        return reason == null || reason.isBlank() ? null : reason.trim();
    }
}
