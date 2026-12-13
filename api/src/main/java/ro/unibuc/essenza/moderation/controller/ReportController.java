package ro.unibuc.essenza.moderation.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.moderation.domain.ReportTarget;
import ro.unibuc.essenza.moderation.dto.ReportRequest;
import ro.unibuc.essenza.moderation.service.ModerationService;

@RestController
public class ReportController {

    private final ModerationService moderation;
    private final CurrentUser currentUser;

    public ReportController(ModerationService moderation, CurrentUser currentUser) {
        this.moderation = moderation;
        this.currentUser = currentUser;
    }

    @PostMapping("/reviews/{id}/report")
    public ResponseEntity<Void> reportReview(@PathVariable long id,
                                             @Valid @RequestBody(required = false) ReportRequest request) {
        return report(ReportTarget.REVIEW, id, request);
    }

    @PostMapping("/articles/{id}/report")
    public ResponseEntity<Void> reportArticle(@PathVariable long id,
                                              @Valid @RequestBody(required = false) ReportRequest request) {
        return report(ReportTarget.ARTICLE, id, request);
    }

    private ResponseEntity<Void> report(ReportTarget target, long id, ReportRequest request) {
        moderation.report(currentUser.requireId(), target, id, request == null ? null : request.trimmedReason());
        return ResponseEntity.noContent().build();
    }
}
