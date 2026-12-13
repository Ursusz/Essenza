package ro.unibuc.essenza.request.dto;

import java.time.Instant;
import java.util.UUID;
import ro.unibuc.essenza.request.domain.PerfumeRequest;
import ro.unibuc.essenza.request.domain.PerfumeRequestStatus;

/** @param requester display name of the member; filled only in the admin list */
public record PerfumeRequestView(
        long id,
        UUID scanId,
        String brand,
        String name,
        String concentration,
        String note,
        PerfumeRequestStatus status,
        String adminComment,
        Long perfumeId,
        String requester,
        Instant createdAt,
        Instant reviewedAt) {

    public static PerfumeRequestView of(PerfumeRequest r, String requester) {
        return new PerfumeRequestView(r.getId(), r.getScanId(), r.getBrandName(), r.getPerfumeName(),
                r.getConcentration(), r.getNote(), r.getStatus(), r.getAdminComment(), r.getPerfumeId(),
                requester, r.getCreatedAt(), r.getReviewedAt());
    }
}
