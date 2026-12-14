package ro.unibuc.essenza.request.service;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.catalog.service.PerfumeCreationService;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.request.domain.PerfumeRequest;
import ro.unibuc.essenza.request.domain.PerfumeRequestStatus;
import ro.unibuc.essenza.request.dto.ApproveRequest;
import ro.unibuc.essenza.request.dto.NewPerfumeRequest;
import ro.unibuc.essenza.request.dto.PerfumeRequestView;
import ro.unibuc.essenza.request.event.PerfumeRequestReviewed;
import ro.unibuc.essenza.request.event.PerfumeRequestSubmitted;
import ro.unibuc.essenza.request.repository.PerfumeRequestRepository;
import ro.unibuc.essenza.scan.service.ScanLookupService;

/**
 * Requests to add a perfume that the scan or the search didn't find: a member submits one,
 * an admin approves it (the perfume enters the catalog) or rejects it with a reason.
 * Both steps are published as events, for the notifications.
 */
@Service
public class PerfumeRequestService {

    // Keeps one member from flooding the admin queue.
    static final int MAX_PENDING_PER_USER = 10;

    private final PerfumeRequestRepository requests;
    private final PerfumeCreationService catalog;
    private final ScanLookupService scans;
    private final AuthService users;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PerfumeRequestService(PerfumeRequestRepository requests, PerfumeCreationService catalog,
                                 ScanLookupService scans, AuthService users, ApplicationEventPublisher events,
                                 Clock clock) {
        this.requests = requests;
        this.catalog = catalog;
        this.scans = scans;
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public PerfumeRequestView submit(long userId, NewPerfumeRequest request) {
        if (request.scanId() != null && !scans.exists(request.scanId())) {
            throw new NotFoundException("Scanarea", request.scanId());
        }
        if (requests.countByUserIdAndStatus(userId, PerfumeRequestStatus.PENDING) >= MAX_PENDING_PER_USER) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_PENDING_REQUESTS",
                    "Ai deja " + MAX_PENDING_PER_USER + " cereri în așteptare. Așteaptă răspunsul administratorului.");
        }
        PerfumeRequest saved = requests.save(new PerfumeRequest(userId, request.scanId(), request.brand().trim(),
                request.name().trim(), blankToNull(request.concentration()), blankToNull(request.note()),
                clock.instant()));
        String userName = users.displayNames(List.of(userId)).getOrDefault(userId, "Un membru");
        events.publishEvent(new PerfumeRequestSubmitted(saved.getId(), userId, userName, perfume(saved)));
        return PerfumeRequestView.of(saved, null);
    }

    @Transactional(readOnly = true)
    public List<PerfumeRequestView> mine(long userId) {
        return requests.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(r -> PerfumeRequestView.of(r, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PerfumeRequestView> byStatus(PerfumeRequestStatus status) {
        List<PerfumeRequest> rows = requests.findByStatusOrderByCreatedAtAsc(status);
        Map<Long, String> names = users.displayNames(rows.stream().map(PerfumeRequest::getUserId).distinct().toList());
        return rows.stream().map(r -> PerfumeRequestView.of(r, names.get(r.getUserId()))).toList();
    }

    @Transactional
    public PerfumeRequestView approve(long adminId, long requestId, ApproveRequest decision) {
        PerfumeRequest request = pending(requestId);
        String brand = orElse(decision.brand(), request.getBrandName());
        String name = orElse(decision.name(), request.getPerfumeName());
        String concentration = decision.concentration() == null
                ? request.getConcentration() : blankToNull(decision.concentration());
        long perfumeId = catalog.create(brand, name, concentration);
        request.approve(perfumeId, adminId, brand, name, concentration, blankToNull(decision.comment()), clock.instant());
        events.publishEvent(new PerfumeRequestReviewed(request.getId(), request.getUserId(), true, perfume(request),
                perfumeId, request.getAdminComment()));
        return PerfumeRequestView.of(request, null);
    }

    @Transactional
    public PerfumeRequestView reject(long adminId, long requestId, String comment) {
        PerfumeRequest request = pending(requestId);
        request.reject(adminId, comment.trim(), clock.instant());
        events.publishEvent(new PerfumeRequestReviewed(request.getId(), request.getUserId(), false, perfume(request),
                null, request.getAdminComment()));
        return PerfumeRequestView.of(request, null);
    }

    private PerfumeRequest pending(long requestId) {
        PerfumeRequest request = requests.findForReview(requestId)
                .orElseThrow(() -> new NotFoundException("Cererea", requestId));
        if (request.getStatus() != PerfumeRequestStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "REQUEST_ALREADY_REVIEWED",
                    "Cererea a fost deja " + (request.getStatus() == PerfumeRequestStatus.APPROVED
                            ? "aprobată." : "respinsă."));
        }
        return request;
    }

    private static String perfume(PerfumeRequest request) {
        return request.getBrandName() + " " + request.getPerfumeName()
                + (request.getConcentration() == null ? "" : " " + request.getConcentration());
    }

    private static String orElse(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
