package com.anandham.foodmonitor.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record FoodRecordDto(
        Long id,
        LocalDate assignmentDate,
        Long cookingAssignmentId,
        String mealInfo,
        String notes,
        MemberSummaryDto lastUpdatedBy,
        Instant updatedAt,
        List<MemberSummaryDto> assignedCooks,
        List<FoodItemDto> items) {

    public record FoodItemDto(
            Long id,
            String itemName,
            String quantityOrPortion,
            String notes,
            MemberSummaryDto addedBy,
            Instant updatedAt) {
    }
}
