package ro.unibuc.essenza.social.dto;

import java.time.Instant;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;

/** A scan or a review of a followed member; {@code rating} only for reviews. */
public record Activity(String kind, MemberCard member, PerfumeSummary perfume, Integer rating, Instant at) {
}
