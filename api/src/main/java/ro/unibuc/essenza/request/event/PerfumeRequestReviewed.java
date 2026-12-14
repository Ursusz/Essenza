package ro.unibuc.essenza.request.event;

/** An admin approved (perfumeId set) or rejected a perfume request. */
public record PerfumeRequestReviewed(long requestId, long userId, boolean approved, String perfume, Long perfumeId,
                                     String comment) {
}
