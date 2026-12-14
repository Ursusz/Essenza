package ro.unibuc.essenza.request.event;

/** A member asked for a perfume to be added; {@code perfume} is "Brand Name Concentration". */
public record PerfumeRequestSubmitted(long requestId, long userId, String userName, String perfume) {
}
