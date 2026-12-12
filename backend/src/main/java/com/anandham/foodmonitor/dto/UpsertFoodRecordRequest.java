package com.anandham.foodmonitor.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpsertFoodRecordRequest(
        @NotBlank(message = "Meal summary is required")
        @Size(max = 255, message = "Meal information must be at most 255 characters")
        String mealInfo,

        @Size(max = 2000, message = "Notes must be at most 2000 characters")
        String notes,

        @NotEmpty(message = "At least one food item is required")
        List<@Valid FoodItemInput> items) {

    public record FoodItemInput(
            @NotBlank(message = "Food item name is required")
            @Size(max = 120, message = "Food item name must be at most 120 characters")
            String itemName,

            @NotBlank(message = "Quantity or portion is required")
            @Size(max = 80, message = "Quantity/portion must be at most 80 characters")
            String quantityOrPortion,

            @Size(max = 255, message = "Item notes must be at most 255 characters")
            String notes) {
    }
}
