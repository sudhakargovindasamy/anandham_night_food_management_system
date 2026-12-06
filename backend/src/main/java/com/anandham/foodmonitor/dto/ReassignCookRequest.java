package com.anandham.foodmonitor.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReassignCookRequest(
        @Min(value = 1, message = "Slot order must be 1 or 2")
        @Max(value = 2, message = "Slot order must be 1 or 2")
        short slotOrder,
        @NotNull(message = "New member ID is required")
        Long newMemberId,
        @NotBlank(message = "Replacement reason is required")
        @Size(max = 250, message = "Reason must be at most 250 characters")
        String reason) {
}
