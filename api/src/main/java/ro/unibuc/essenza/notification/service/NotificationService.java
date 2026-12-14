package ro.unibuc.essenza.notification.service;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.notification.domain.NotificationType;
import ro.unibuc.essenza.notification.dto.NotificationView;
import ro.unibuc.essenza.notification.dto.UnreadCount;
import ro.unibuc.essenza.notification.repository.NotificationRepository;

/** In-app notifications: written by {@link NotificationListener}, read by their recipient. */
@Service
public class NotificationService {

    static final int MAX_LIMIT = 100;

    private final NotificationRepository notifications;
    private final AuthService users;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, AuthService users, Clock clock) {
        this.notifications = notifications;
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<NotificationView> list(long userId, int limit) {
        return notifications.list(userId, Math.max(1, Math.min(limit, MAX_LIMIT)));
    }

    @Transactional(readOnly = true)
    public UnreadCount unreadCount(long userId) {
        return new UnreadCount(notifications.unreadCount(userId));
    }

    @Transactional
    public void markRead(long userId, long id) {
        if (!notifications.markRead(userId, id, clock.instant())) {
            throw new NotFoundException("Notificarea", id);
        }
    }

    @Transactional
    public void markAllRead(long userId) {
        notifications.markAllRead(userId, clock.instant());
    }

    void toUser(long userId, NotificationType type, String title, String body, String link) {
        notifications.insert(userId, type, title, body, link, null, clock.instant());
    }

    /**
     * To every admin except {@code exceptUserId} (an admin who did it himself). An admin's unread
     * notification about the same {@code ref} is updated instead of adding another one.
     */
    void toAdmins(NotificationType type, String ref, String title, String body, String link, Long exceptUserId) {
        for (long adminId : users.adminIds()) {
            if (exceptUserId != null && adminId == exceptUserId) {
                continue;
            }
            if (!notifications.refreshUnread(adminId, type, ref, title, body, clock.instant())) {
                notifications.insert(adminId, type, title, body, link, ref, clock.instant());
            }
        }
    }

    /** The admins' notifications about {@code ref} need no more attention (another admin handled it). */
    void settle(NotificationType type, String ref) {
        notifications.markReadByRef(type, ref, clock.instant());
    }
}
