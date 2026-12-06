package com.paysplit.notification;

import com.paysplit.common.ApiException;
import com.paysplit.common.PageResponse;
import com.paysplit.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "In-app alerts for verification, splits, transfers and security events")
public class NotificationController {

    private final NotificationRepository repository;
    private final Clock clock;

    public NotificationController(NotificationRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public record NotificationView(Long id, NotificationType type, String title, String body, boolean read,
                                   Instant createdAt) {
        static NotificationView from(Notification n) {
            return new NotificationView(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getReadAt() != null,
                    n.getCreatedAt());
        }
    }

    @GetMapping
    @Operation(summary = "List my notifications, newest first")
    public PageResponse<NotificationView> list(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(repository.findByUserIdOrderByCreatedAtDesc(CurrentUser.id(),
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100))), NotificationView::from);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Number of unread notifications")
    public UnreadCount unread() {
        return new UnreadCount(repository.countByUserIdAndReadAtIsNull(CurrentUser.id()));
    }

    @PostMapping("/{id}/read")
    @Transactional
    @Operation(summary = "Mark a notification as read")
    public NotificationView markRead(@PathVariable Long id) {
        Notification n = repository.findByIdAndUserId(id, CurrentUser.id())
                .orElseThrow(() -> ApiException.notFound("Notification"));
        n.markRead(Instant.now(clock));
        return NotificationView.from(n);
    }

    public record UnreadCount(long unread) {}
}
