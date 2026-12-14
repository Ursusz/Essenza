package ro.unibuc.essenza.notification.controller;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.notification.dto.NotificationView;
import ro.unibuc.essenza.notification.dto.UnreadCount;
import ro.unibuc.essenza.notification.service.NotificationService;

// Members only (SecurityConfig); everyone sees just their own notifications.
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService notifications;
    private final CurrentUser currentUser;

    public NotificationController(NotificationService notifications, CurrentUser currentUser) {
        this.notifications = notifications;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<NotificationView> list(@RequestParam(defaultValue = "50") int limit) {
        return notifications.list(currentUser.requireId(), limit);
    }

    @GetMapping("/unread-count")
    public UnreadCount unreadCount() {
        return notifications.unreadCount(currentUser.requireId());
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@PathVariable long id) {
        notifications.markRead(currentUser.requireId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public ResponseEntity<Void> markAllRead() {
        notifications.markAllRead(currentUser.requireId());
        return ResponseEntity.noContent().build();
    }
}
