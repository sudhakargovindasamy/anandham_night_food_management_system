package com.anandham.foodmonitor.dto;

import com.anandham.foodmonitor.entity.AssignmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record CookingAssignmentDto(
        Long id,
        LocalDate assignmentDate,
        AssignmentStatus status,
        Instant completedAt,
        String notes,
        List<CookingSlotDto> cooks) {

    public record CookingSlotDto(
            short slotOrder,
            MemberSummaryDto member) {
    }
}
