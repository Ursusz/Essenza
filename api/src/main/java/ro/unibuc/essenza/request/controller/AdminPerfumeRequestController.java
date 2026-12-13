package ro.unibuc.essenza.request.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.request.domain.PerfumeRequestStatus;
import ro.unibuc.essenza.request.dto.ApproveRequest;
import ro.unibuc.essenza.request.dto.PerfumeRequestView;
import ro.unibuc.essenza.request.dto.RejectRequest;
import ro.unibuc.essenza.request.service.PerfumeRequestService;

// /admin/** requires the ADMIN role (SecurityConfig).
@RestController
@RequestMapping("/admin/perfume-requests")
public class AdminPerfumeRequestController {

    private final PerfumeRequestService requests;
    private final CurrentUser currentUser;

    public AdminPerfumeRequestController(PerfumeRequestService requests, CurrentUser currentUser) {
        this.requests = requests;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<PerfumeRequestView> list(@RequestParam(defaultValue = "PENDING") PerfumeRequestStatus status) {
        return requests.byStatus(status);
    }

    @PostMapping("/{id}/approve")
    public PerfumeRequestView approve(@PathVariable long id, @Valid @RequestBody(required = false) ApproveRequest decision) {
        return requests.approve(currentUser.requireId(), id,
                decision == null ? new ApproveRequest(null, null, null, null) : decision);
    }

    @PostMapping("/{id}/reject")
    public PerfumeRequestView reject(@PathVariable long id, @Valid @RequestBody RejectRequest decision) {
        return requests.reject(currentUser.requireId(), id, decision.comment());
    }
}
