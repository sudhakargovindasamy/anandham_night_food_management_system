package com.anandham.foodmonitor.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record GenerateScheduleRequest(
        @NotNull(message = "Start date is required")
        LocalDate startDate,
        @NotNull(message = "End date is required")
        LocalDate endDate,
        boolean allowSameDayOverlap) {
}
