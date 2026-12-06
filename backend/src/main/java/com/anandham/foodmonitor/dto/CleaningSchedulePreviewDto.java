package com.anandham.foodmonitor.dto;

import java.time.LocalDate;

public record CleaningSchedulePreviewDto(
        long activeMemberCount,
        int durationDays,
        LocalDate todayDate,
        LocalDate tomorrowDate,
        boolean todayCompleted,
        String todayStatus,
        String todayCleanerName,
        long overduePendingCount,
        LocalDate earliestOverdueDate,
        String earliestOverdueMemberName,
        long futurePendingFromTodayCount,
        long futurePendingFromTomorrowCount) {
}
