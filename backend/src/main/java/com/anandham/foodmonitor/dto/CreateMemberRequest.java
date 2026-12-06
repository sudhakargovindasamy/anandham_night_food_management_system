package com.anandham.foodmonitor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateMemberRequest(
        @NotBlank(message = "Member ID is required")
        @Size(max = 30, message = "Member ID must be at most 30 characters")
        String memberCode,

        @NotBlank(message = "Full name is required")
        @Size(max = 120, message = "Full name must be at most 120 characters")
        String fullName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+?[0-9][0-9\\s\\-]{7,19}$", message = "Phone number must be 8-20 valid phone characters")
        String phoneNumber,

        LocalDate registrationDate,

        @Size(min = 3, max = 60, message = "Username must be between 3 and 60 characters")
        String username,

        @Size(min = 8, max = 100, message = "Initial password must be between 8 and 100 characters")
        String initialPassword) {
}
