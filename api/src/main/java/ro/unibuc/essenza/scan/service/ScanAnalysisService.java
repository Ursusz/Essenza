package ro.unibuc.essenza.scan.service;

import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.scan.domain.QualityIssue;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.dto.ScanAnalysisRequest;
import ro.unibuc.essenza.scan.repository.ScanRepository;

@Service
public class ScanAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(ScanAnalysisService.class);

    private final ScanRepository scanRepository;
    private final EssenzaProperties.Scan scanProperties;

    public ScanAnalysisService(ScanRepository scanRepository, EssenzaProperties properties) {
        this.scanRepository = scanRepository;
        this.scanProperties = properties.scan();
    }

    public enum Outcome {
        APPLIED,
        /** The scan was no longer PROCESSING (duplicate or late callback). */
        IGNORED
    }

    @Transactional
    public Outcome applyAnalysis(UUID scanId, ScanAnalysisRequest analysis) {
        if (!scanRepository.existsById(scanId)) {
            throw new NotFoundException("Scanarea", scanId);
        }
        validateEmbedding(analysis);

        int updated = analysis.hasQualityIssues()
                ? rejectForQuality(scanId, analysis)
                : decideRecognition(scanId, analysis);

        Outcome outcome = updated == 1 ? Outcome.APPLIED : Outcome.IGNORED;
        log.info("Analysis for scan {}: {} (quality issues: {})", scanId, outcome, analysis.qualityIssues());
        return outcome;
    }

    private int rejectForQuality(UUID scanId, ScanAnalysisRequest analysis) {
        List<String> issues = analysis.qualityIssues().stream()
                .distinct()
                .map(QualityIssue::name)
                .toList();
        return scanRepository.completeAnalysis(
                scanId, ScanStatus.REJECTED_QUALITY, analysis.qualityScore(), issues, null);
    }

    // TODO SPRINT 2 (Implementare 10 - decision): cosine search over the N nearest images with the same
    // model_version, best score per perfume, MATCHED/AMBIGUOUS/NOT_FOUND by thresholds, save top 3 candidates.
    // With an empty catalog the algorithm's result is NOT_FOUND anyway (s1 = 0 < tau_low).
    private int decideRecognition(UUID scanId, ScanAnalysisRequest analysis) {
        return scanRepository.completeAnalysis(
                scanId, ScanStatus.NOT_FOUND, analysis.qualityScore(), List.of(), null);
    }

    private void validateEmbedding(ScanAnalysisRequest analysis) {
        float[] embedding = analysis.embedding();
        if (embedding != null && embedding.length != scanProperties.embeddingDimensions()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_EMBEDDING",
                    "Embedding-ul are " + embedding.length + " dimensiuni, se așteaptă "
                            + scanProperties.embeddingDimensions());
        }
    }
}
