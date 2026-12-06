package com.anandham.foodmonitor.dto;

import com.anandham.foodmonitor.entity.AssignmentType;
import java.time.Instant;
import java.time.LocalDate;

public record AssignmentHistoryDto(
        Long id,
        AssignmentType assignmentType,
        LocalDate assignmentDate,
        MemberSummaryDto member,
        String action,
        String performedByUsername,
        String details,
        Instant createdAt) {
}
