package com.anandham.foodmonitor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReassignCleanerRequest(
        @NotNull(message = "New member ID is required")
        Long newMemberId,
        @NotBlank(message = "Replacement reason is required")
        @Size(max = 250, message = "Reason must be at most 250 characters")
        String reason) {
}
