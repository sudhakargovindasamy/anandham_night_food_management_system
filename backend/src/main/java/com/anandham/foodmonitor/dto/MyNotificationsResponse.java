package com.anandham.foodmonitor.dto;

import java.util.List;

public record MyNotificationsResponse(
        long unreadCount,
        List<NotificationDto> notifications) {
}
