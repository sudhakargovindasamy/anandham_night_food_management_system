package com.anandham.foodmonitor.dto;

import com.anandham.foodmonitor.entity.NotificationChannel;
import com.anandham.foodmonitor.entity.NotificationDeliveryStatus;
import com.anandham.foodmonitor.entity.NotificationType;
import java.time.Instant;
import java.time.LocalDate;

public record NotificationDto(
        Long id,
        Long recipientMemberId,
        String recipientName,
        String recipientPhone,
        NotificationType type,
        NotificationChannel channel,
        String title,
        String message,
        LocalDate referenceDate,
        NotificationDeliveryStatus deliveryStatus,
        String providerName,
        String errorMessage,
        boolean read,
        Instant sentAt,
        Instant createdAt) {
}
