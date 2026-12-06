package com.anandham.foodmonitor.dto;

import java.time.LocalDate;
import java.util.List;

public record DashboardSummaryDto(
        LocalDate today,
        LocalDate activeDutyDate,
        boolean showingTomorrow,
        long totalActiveMembers,
        long pendingResponsibilitiesCount,
        long completedResponsibilitiesCount,
        long todayPendingCount,
        long todayCompletedCount,
        CookingAssignmentDto todayCooking,
        CleaningAssignmentDto todayCleaning,
        FoodRecordDto todayFood,
        CookingAssignmentDto activeCooking,
        CleaningAssignmentDto activeCleaning,
        FoodRecordDto activeFood,
        List<CookingAssignmentDto> upcomingCooking,
        List<CleaningAssignmentDto> upcomingCleaning,
        List<MemberWorkloadDto> memberWorkload) {

    public record MemberWorkloadDto(
            Long memberId,
            String memberCode,
            String fullName,
            String status,
            long cookingCount,
            long cleaningCount,
            long totalResponsibilities,
            long completedResponsibilities,
            long pendingResponsibilities) {
    }
}
