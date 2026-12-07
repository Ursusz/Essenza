package ro.unibuc.essenza.scan.controller;

import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.scan.dto.ScanConfirmRequest;
import ro.unibuc.essenza.scan.dto.ScanConfirmationResponse;
import ro.unibuc.essenza.scan.dto.ScanRejectionResponse;
import ro.unibuc.essenza.scan.service.ScanResultService;

// Kept apart from POST /scans and GET /scans/{id} (Implementare 7, Apostol) to avoid editing the same file.
@RestController
@RequestMapping("/scans")
public class ScanResultController {

    private final ScanResultService resultService;

    public ScanResultController(ScanResultService resultService) {
        this.resultService = resultService;
    }

    @PostMapping("/{id}/confirm")
    public ScanConfirmationResponse confirm(@PathVariable UUID id,
                                            @RequestBody(required = false) ScanConfirmRequest request) {
        return resultService.confirm(id, request == null ? null : request.perfumeId());
    }

    @PostMapping("/{id}/reject")
    public ScanRejectionResponse reject(@PathVariable UUID id) {
        return resultService.reject(id);
    }
}
