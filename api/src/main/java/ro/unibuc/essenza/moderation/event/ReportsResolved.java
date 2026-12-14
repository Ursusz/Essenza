package ro.unibuc.essenza.moderation.event;

import java.util.List;
import ro.unibuc.essenza.moderation.domain.ReportTarget;

/**
 * An admin answered the reports of a review or an article: hid the content or kept it.
 *
 * @param reporterIds members whose open reports were closed
 * @param link        where to go from the answer (the perfume page when a review was hidden)
 */
public record ReportsResolved(ReportTarget target, long targetId, String label, String link, boolean hidden,
                              String comment, List<Long> reporterIds) {
}
