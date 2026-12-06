package com.anandham.foodmonitor.dto;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserProfileDto user) {
}
