package ro.unibuc.essenza.moderation.event;

import ro.unibuc.essenza.moderation.domain.ReportTarget;

/**
 * A member reported a review or an article.
 *
 * @param label       what was reported, for messages: "recenzia lui Ana pentru Dior Fahrenheit"
 * @param link        where the content can be seen
 * @param openReports open reports of the content, this one included
 */
public record ContentReported(long reporterId, ReportTarget target, long targetId, String label, String link,
                              String reason, int openReports) {
}
