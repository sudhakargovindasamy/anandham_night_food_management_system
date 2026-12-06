package com.anandham.foodmonitor.dto;

public record UserProfileDto(
        Long userId,
        String username,
        String role,
        Long memberId,
        String memberCode,
        String fullName,
        String phoneNumber) {
}
