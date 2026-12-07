package ro.unibuc.essenza.scan.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeSimilarity;
import ro.unibuc.essenza.catalog.dto.VisualSearchResult;
import ro.unibuc.essenza.catalog.service.VisualSearchService;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.scan.domain.QualityIssue;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanCandidate;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.scan.dto.ScanAnalysisRequest;
import ro.unibuc.essenza.scan.repository.ScanCandidateRepository;
import ro.unibuc.essenza.scan.repository.ScanRepository;

@Service
public class ScanAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(ScanAnalysisService.class);

    private final ScanRepository scanRepository;
    private final ScanCandidateRepository candidateRepository;
    private final VisualSearchService visualSearch;
    private final RecognitionPolicy policy;
    private final EssenzaProperties.Scan scanProperties;

    public ScanAnalysisService(ScanRepository scanRepository, ScanCandidateRepository candidateRepository,
                               VisualSearchService visualSearch, RecognitionPolicy policy,
                               EssenzaProperties properties) {
        this.scanRepository = scanRepository;
        this.candidateRepository = candidateRepository;
        this.visualSearch = visualSearch;
        this.policy = policy;
        this.scanProperties = properties.scan();
    }

    public enum Outcome {
        APPLIED,
        /** The scan was no longer PROCESSING (duplicate or late callback). */
        IGNORED
    }

    @Transactional
    public Outcome applyAnalysis(UUID scanId, ScanAnalysisRequest analysis) {
        Scan scan = scanRepository.findById(scanId).orElseThrow(() -> new NotFoundException("Scanarea", scanId));
        validateEmbedding(analysis);

        Outcome outcome;
        if (scan.getStatus() != ScanStatus.PROCESSING) {
            outcome = Outcome.IGNORED;
        } else {
            int updated = analysis.hasQualityIssues()
                    ? rejectForQuality(scanId, analysis)
                    : decideRecognition(scanId, analysis);
            outcome = updated == 1 ? Outcome.APPLIED : Outcome.IGNORED;
        }
        log.info("Analysis for scan {}: {} (quality issues: {})", scanId, outcome, analysis.qualityIssues());
        return outcome;
    }

    private int rejectForQuality(UUID scanId, ScanAnalysisRequest analysis) {
        List<String> issues = analysis.qualityIssues().stream()
                .distinct()
                .map(QualityIssue::name)
                .toList();
        return scanRepository.completeAnalysis(
                scanId, ScanStatus.REJECTED_QUALITY, analysis.qualityScore(), issues, null, null);
    }

    private int decideRecognition(UUID scanId, ScanAnalysisRequest analysis) {
        VisualSearchResult result = visualSearch.search(
                analysis.embedding(), analysis.modelVersion(), scanProperties.neighbours());
        List<PerfumeSimilarity> candidates = result.candidates();

        ScanStatus status = policy.decide(result.topSimilarity(), result.runnerUpSimilarity());
        Double topScore = candidates.isEmpty() ? null : result.topSimilarity();
        Long matchedPerfumeId = status == ScanStatus.MATCHED ? candidates.getFirst().perfumeId() : null;

        int updated = scanRepository.completeAnalysis(
                scanId, status, analysis.qualityScore(), List.of(), topScore, matchedPerfumeId);
        if (updated == 1) {
            List<ScanCandidate> rows = new ArrayList<>();
            for (int i = 0; i < candidates.size(); i++) {
                PerfumeSimilarity candidate = candidates.get(i);
                rows.add(new ScanCandidate(scanId, i + 1, candidate.perfumeId(), candidate.similarity()));
            }
            candidateRepository.saveAll(rows);
        }
        return updated;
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
