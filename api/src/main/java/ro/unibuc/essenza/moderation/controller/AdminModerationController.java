package ro.unibuc.essenza.moderation.controller;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.moderation.domain.ReportTarget;
import ro.unibuc.essenza.moderation.dto.ModerationItem;
import ro.unibuc.essenza.moderation.service.ModerationService;

@RestController
@RequestMapping("/admin/moderation")
public class AdminModerationController {

    private final ModerationService moderation;

    public AdminModerationController(ModerationService moderation) {
        this.moderation = moderation;
    }

    @GetMapping("/reports")
    public List<ModerationItem> reports() {
        return moderation.queue();
    }

    @GetMapping("/hidden")
    public List<ModerationItem> hidden() {
        return moderation.hidden();
    }

    @PostMapping("/{target}/{id}/hide")
    public ResponseEntity<Void> hide(@PathVariable ReportTarget target, @PathVariable long id) {
        moderation.hide(target, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{target}/{id}/restore")
    public ResponseEntity<Void> restore(@PathVariable ReportTarget target, @PathVariable long id) {
        moderation.restore(target, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{target}/{id}/dismiss")
    public ResponseEntity<Void> dismiss(@PathVariable ReportTarget target, @PathVariable long id) {
        moderation.dismiss(target, id);
        return ResponseEntity.noContent().build();
    }
}
