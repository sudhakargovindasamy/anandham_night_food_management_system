package com.anandham.foodmonitor.dto;

import java.time.LocalDate;

public record ReminderDispatchResponse(
        LocalDate targetDate,
        int dispatchedCount) {
}
