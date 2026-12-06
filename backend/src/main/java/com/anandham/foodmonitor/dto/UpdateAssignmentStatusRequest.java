package com.anandham.foodmonitor.dto;

import com.anandham.foodmonitor.entity.AssignmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateAssignmentStatusRequest(
        @NotNull(message = "Status is required")
        AssignmentStatus status,
        @Size(max = 250, message = "Notes must be at most 250 characters")
        String notes) {
}
