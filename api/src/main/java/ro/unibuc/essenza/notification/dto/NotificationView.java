package ro.unibuc.essenza.notification.dto;

import java.time.Instant;
import ro.unibuc.essenza.notification.domain.NotificationType;

/** One notification; {@code link} is a path of the web app. */
public record NotificationView(long id, NotificationType type, String title, String body, String link,
                               Instant createdAt, boolean read) {
}
