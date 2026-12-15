package ro.unibuc.essenza.notification.service;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ro.unibuc.essenza.gamification.event.InfluencersChosen;
import ro.unibuc.essenza.social.event.UserFollowed;
import ro.unibuc.essenza.moderation.domain.ReportTarget;
import ro.unibuc.essenza.moderation.event.ContentReported;
import ro.unibuc.essenza.moderation.event.ReportsResolved;
import ro.unibuc.essenza.notification.domain.NotificationType;
import ro.unibuc.essenza.request.event.PerfumeRequestReviewed;
import ro.unibuc.essenza.request.event.PerfumeRequestSubmitted;

/**
 * Turns the events of the other modules into notifications. The listeners run in the transaction
 * of the action, so a notification exists only if the action itself was saved.
 */
@Component
public class NotificationListener {

    static final String MODERATION_LINK = "/admin/moderation";
    static final String REQUESTS_ADMIN_LINK = "/admin/perfume-requests";
    static final String REQUESTS_LINK = "/perfume-requests";
    static final String LEADERBOARD_LINK = "/leaderboard";

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.of("ro"));

    private final NotificationService notifications;

    public NotificationListener(NotificationService notifications) {
        this.notifications = notifications;
    }

    @EventListener
    public void on(ContentReported event) {
        boolean review = event.target() == ReportTarget.REVIEW;
        String times = event.openReports() > 1 ? " de " + times(event.openReports()) : "";
        String reason = event.reason() != null ? " Motiv: „" + event.reason() + "”." : "";
        notifications.toAdmins(NotificationType.CONTENT_REPORTED, ref(event.target(), event.targetId()),
                review ? "Recenzie raportată" : "Articol raportat",
                capitalize(event.label()) + " a fost " + (review ? "raportată" : "raportat") + times + "." + reason,
                MODERATION_LINK, event.reporterId());
        notifications.toUser(event.reporterId(), NotificationType.REPORT_RECEIVED, "Raportare înregistrată",
                "Am primit raportarea ta pentru " + event.label() + ". Te anunțăm când un administrator o verifică.",
                event.link());
    }

    @EventListener
    public void on(ReportsResolved event) {
        boolean review = event.target() == ReportTarget.REVIEW;
        notifications.settle(NotificationType.CONTENT_REPORTED, ref(event.target(), event.targetId()));
        String body = event.hidden()
                ? capitalize(event.label()) + " a fost " + (review ? "ascunsă" : "ascuns")
                        + " în urma raportării tale. Mulțumim!"
                : "Am verificat " + event.label() + " și " + (review ? "rămâne publicată" : "rămâne publicat")
                        + ": nu încalcă regulile comunității.";
        String comment = event.comment() != null ? " Mesajul administratorului: „" + event.comment() + "”." : "";
        for (long reporterId : event.reporterIds()) {
            notifications.toUser(reporterId, NotificationType.REPORT_RESOLVED, "Răspuns la raportarea ta",
                    body + comment, event.link());
        }
    }

    @EventListener
    public void on(PerfumeRequestSubmitted event) {
        notifications.toAdmins(NotificationType.PERFUME_REQUESTED, "REQUEST:" + event.requestId(),
                "Cerere nouă de parfum", event.userName() + " a cerut adăugarea parfumului " + event.perfume() + ".",
                REQUESTS_ADMIN_LINK, event.userId());
    }

    @EventListener
    public void on(PerfumeRequestReviewed event) {
        notifications.settle(NotificationType.PERFUME_REQUESTED, "REQUEST:" + event.requestId());
        String comment = event.comment() != null ? " Mesajul administratorului: „" + event.comment() + "”." : "";
        if (event.approved()) {
            notifications.toUser(event.userId(), NotificationType.PERFUME_REQUEST_APPROVED, "Cerere aprobată",
                    event.perfume() + " a fost adăugat în catalog. Mulțumim!" + comment,
                    "/perfumes/" + event.perfumeId());
        } else {
            notifications.toUser(event.userId(), NotificationType.PERFUME_REQUEST_REJECTED, "Cerere respinsă",
                    "Cererea pentru " + event.perfume() + " a fost respinsă." + comment, REQUESTS_LINK);
        }
    }

    @EventListener
    public void on(UserFollowed event) {
        notifications.toUser(event.followeeId(), NotificationType.NEW_FOLLOWER, "Un urmăritor nou",
                event.followerName() + " a început să te urmărească.", "/users/" + event.followerId());
    }

    @EventListener
    public void on(InfluencersChosen event) {
        String month = MONTH.format(event.month());
        String body = event.influencers() > 0
                ? "Primii " + event.influencers() + " din clasamentul pe " + month
                        + " sunt influencerii lunii următoare."
                : "Nimeni nu a strâns puncte în " + month + ", deci nu a fost ales niciun influencer.";
        notifications.toAdmins(NotificationType.INFLUENCERS_CHOSEN, "MONTH:" + event.month(),
                "Clasamentul lunar a fost calculat", body, LEADERBOARD_LINK, null);
    }

    static String ref(ReportTarget target, long id) {
        return target.name() + ":" + id;
    }

    /** Romanian numerals take "de" from 20 on: "de 3 ori", "de 20 de ori". */
    static String times(int n) {
        int rest = n % 100;
        return n + (n >= 20 && (rest == 0 || rest >= 20) ? " de ori" : " ori");
    }

    private static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
