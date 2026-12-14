package ro.unibuc.essenza.notification.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.unibuc.essenza.notification.domain.NotificationType;
import ro.unibuc.essenza.notification.dto.NotificationView;

@Repository
public class NotificationRepository {

    private final JdbcTemplate jdbc;

    public NotificationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(long userId, NotificationType type, String title, String body, String link, String ref,
                       Instant at) {
        jdbc.update("""
                INSERT INTO notification (user_id, type, title, body, link, ref, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, userId, type.name(), title, body, link, ref, Timestamp.from(at));
    }

    /** Rewrites the user's unread notification about {@code ref}; false when there is none. */
    public boolean refreshUnread(long userId, NotificationType type, String ref, String title, String body,
                                 Instant at) {
        return jdbc.update("""
                UPDATE notification SET title = ?, body = ?, created_at = ?
                 WHERE user_id = ? AND type = ? AND ref = ? AND read_at IS NULL
                """, title, body, Timestamp.from(at), userId, type.name(), ref) > 0;
    }

    public List<NotificationView> list(long userId, int limit) {
        return jdbc.query("""
                SELECT id, type, title, body, link, created_at, read_at
                  FROM notification
                 WHERE user_id = ?
                 ORDER BY created_at DESC, id DESC
                 LIMIT ?
                """, (rs, row) -> new NotificationView(rs.getLong("id"), NotificationType.valueOf(rs.getString("type")),
                rs.getString("title"), rs.getString("body"), rs.getString("link"),
                rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("read_at") != null), userId, limit);
    }

    public long unreadCount(long userId) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM notification WHERE user_id = ? AND read_at IS NULL",
                Long.class, userId);
        return count == null ? 0 : count;
    }

    /** False when the notification doesn't exist or belongs to someone else. */
    public boolean markRead(long userId, long id, Instant at) {
        return jdbc.update("""
                UPDATE notification SET read_at = coalesce(read_at, ?) WHERE id = ? AND user_id = ?
                """, Timestamp.from(at), id, userId) > 0;
    }

    public void markAllRead(long userId, Instant at) {
        jdbc.update("UPDATE notification SET read_at = ? WHERE user_id = ? AND read_at IS NULL",
                Timestamp.from(at), userId);
    }

    /** Settles everyone's unread notifications about {@code ref}, e.g. once an admin handled it. */
    public void markReadByRef(NotificationType type, String ref, Instant at) {
        jdbc.update("UPDATE notification SET read_at = ? WHERE type = ? AND ref = ? AND read_at IS NULL",
                Timestamp.from(at), type.name(), ref);
    }
}
