package com.anandham.foodmonitor.notification;

import com.anandham.foodmonitor.entity.NotificationDeliveryStatus;

public record SmsDeliveryResult(
        NotificationDeliveryStatus status,
        String providerName,
        String providerMessageId,
        String errorMessage) {
}
