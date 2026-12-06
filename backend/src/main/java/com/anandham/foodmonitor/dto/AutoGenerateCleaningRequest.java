package com.anandham.foodmonitor.dto;

import jakarta.validation.constraints.NotNull;

public record AutoGenerateCleaningRequest(
        @NotNull(message = "Start option is required")
        CleaningStartOption startOption,
        boolean allowSameDayOverlap) {
}
