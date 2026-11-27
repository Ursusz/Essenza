package ro.unibuc.essenza.scan.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.common.config.ApiPaths;
import ro.unibuc.essenza.common.config.InternalApi;
import ro.unibuc.essenza.scan.dto.ScanAnalysisRequest;
import ro.unibuc.essenza.scan.service.ScanAnalysisService;

@InternalApi
@RestController
@RequestMapping(ApiPaths.INTERNAL + "/scans")
public class InternalScanController {

    private final ScanAnalysisService analysisService;

    public InternalScanController(ScanAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    // 204 whether the result was applied or ignored, so scan-processor never retries an idempotent call.
    @PostMapping("/{id}/analysis")
    public ResponseEntity<Void> submitAnalysis(@PathVariable UUID id,
                                               @Valid @RequestBody ScanAnalysisRequest analysis) {
        analysisService.applyAnalysis(id, analysis);
        return ResponseEntity.noContent().build();
    }
}
