package com.anandham.foodmonitor.dto;

import com.anandham.foodmonitor.entity.MemberStatus;
import java.time.Instant;
import java.time.LocalDate;

public record MemberDto(
        Long id,
        String memberCode,
        String fullName,
        String phoneNumber,
        LocalDate registrationDate,
        MemberStatus status,
        Instant deactivatedAt,
        String username,
        boolean hasLoginAccount) {
}
