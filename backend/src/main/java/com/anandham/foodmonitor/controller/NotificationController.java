package com.anandham.foodmonitor.controller;

import com.anandham.foodmonitor.dto.MyNotificationsResponse;
import com.anandham.foodmonitor.dto.NotificationDto;
import com.anandham.foodmonitor.dto.ReminderDispatchResponse;
import com.anandham.foodmonitor.entity.NotificationChannel;
import com.anandham.foodmonitor.entity.NotificationDeliveryStatus;
import com.anandham.foodmonitor.entity.NotificationType;
import com.anandham.foodmonitor.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "In-app notifications, SMS delivery logs, and reminder dispatch")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/my")
    @Operation(summary = "Get current user's in-app notifications and unread count")
    public ResponseEntity<MyNotificationsResponse> getMyNotifications() {
        return ResponseEntity.ok(notificationService.getMyNotifications());
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark one of the current user's in-app notifications as read")
    public ResponseEntity<NotificationDto> markAsRead(@PathVariable Long id) {
        return ResponseEntity.ok(notificationService.markAsRead(id));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all notification dispatch logs with optional channel, status, and type filters")
    public ResponseEntity<List<NotificationDto>> listAllLogs(
            @RequestParam(required = false) NotificationChannel channel,
            @RequestParam(required = false) NotificationDeliveryStatus deliveryStatus,
            @RequestParam(required = false) NotificationType type) {
        return ResponseEntity.ok(notificationService.getAllNotificationLogs(channel, deliveryStatus, type));
    }

    @PostMapping("/reminders/dispatch")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Dispatch upcoming duty reminders for a target date (defaults to tomorrow)")
    public ResponseEntity<ReminderDispatchResponse> dispatchReminders(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate targetDate) {
        LocalDate effectiveDate = targetDate != null ? targetDate : LocalDate.now().plusDays(1);
        int dispatchedCount = notificationService.dispatchUpcomingReminders(effectiveDate);
        return ResponseEntity.ok(new ReminderDispatchResponse(effectiveDate, dispatchedCount));
    }
}
