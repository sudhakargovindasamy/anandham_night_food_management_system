package com.anandham.foodmonitor.dto;

import com.anandham.foodmonitor.entity.AssignmentStatus;
import java.time.Instant;
import java.time.LocalDate;

public record CleaningAssignmentDto(
        Long id,
        LocalDate assignmentDate,
        AssignmentStatus status,
        Instant completedAt,
        String notes,
        MemberSummaryDto member,
        Instant removedAt,
        String removedByUsername,
        String removalReason,
        String replacementSummary) {
}
