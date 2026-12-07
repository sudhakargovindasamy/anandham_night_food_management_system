package com.anandham.foodmonitor.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ManualBulkCookingAssignmentRequest(
        @NotEmpty(message = "At least one cooking schedule entry is required")
        @Size(max = 31, message = "Cannot save more than 31 cooking days at once")
        List<@Valid ManualCookingAssignmentRequest> entries) {
}
