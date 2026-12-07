package com.anandham.foodmonitor.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record ManualCookingAssignmentRequest(
        @NotNull(message = "Assignment date is required")
        LocalDate assignmentDate,
        @NotEmpty(message = "Select at least 2 active members for cooking")
        @Size(min = 2, max = 3, message = "Assign 2 mandatory cooks (and optionally a 3rd cook)")
        List<@NotNull(message = "Cook member ID cannot be null") Long> memberIds,
        boolean allowSameDayOverlap,
        @Size(max = 500, message = "Notes must be at most 500 characters")
        String notes) {
}
