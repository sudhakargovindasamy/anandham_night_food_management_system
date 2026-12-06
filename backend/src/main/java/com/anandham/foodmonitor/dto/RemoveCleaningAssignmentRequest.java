package com.anandham.foodmonitor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RemoveCleaningAssignmentRequest(
        @NotBlank(message = "Removal reason is required")
        @Size(max = 500, message = "Removal reason must be at most 500 characters")
        String reason,
        @NotNull(message = "Replacement active member is required to cover this cleaning day")
        Long replacementMemberId) {
}
