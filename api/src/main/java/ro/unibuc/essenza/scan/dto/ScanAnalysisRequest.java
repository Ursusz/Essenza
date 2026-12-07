package ro.unibuc.essenza.scan.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import ro.unibuc.essenza.scan.domain.QualityIssue;

/**
 * Body sent by scan-processor. Rejected photo: {@code {"qualityIssues": ["BLURRY"], "qualityScore": 42.7}}.
 * Good photo: {@code {"qualityIssues": [], "qualityScore": 312.5, "embedding": [...1024...], "modelVersion": "clip-vitb32-v0"}}.
 */
public record ScanAnalysisRequest(
        @NotNull List<@NotNull QualityIssue> qualityIssues,
        Double qualityScore,
        float[] embedding,
        @Size(max = 50) String modelVersion) {

    @JsonIgnore
    public boolean hasQualityIssues() {
        return !qualityIssues.isEmpty();
    }

    @JsonIgnore
    @AssertTrue(message = "a photo without quality issues requires embedding and modelVersion")
    public boolean isEmbeddingPresentForGoodPhoto() {
        return qualityIssues == null || hasQualityIssues()
                || (embedding != null && modelVersion != null && !modelVersion.isBlank());
    }
}
