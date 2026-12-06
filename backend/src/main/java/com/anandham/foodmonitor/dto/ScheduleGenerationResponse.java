package com.anandham.foodmonitor.dto;

import java.time.LocalDate;
import java.util.List;

public record ScheduleGenerationResponse<T>(
        int createdCount,
        int skippedCount,
        List<LocalDate> skippedDates,
        List<T> createdAssignments) {
}
