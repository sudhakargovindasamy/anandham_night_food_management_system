package com.anandham.foodmonitor.dto;

import com.anandham.foodmonitor.entity.MemberStatus;

public record MemberSummaryDto(
        Long id,
        String memberCode,
        String fullName,
        String phoneNumber,
        MemberStatus status) {
}
