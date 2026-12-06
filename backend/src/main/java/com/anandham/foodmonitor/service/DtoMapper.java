package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.AssignmentHistoryDto;
import com.anandham.foodmonitor.dto.CleaningAssignmentDto;
import com.anandham.foodmonitor.dto.CookingAssignmentDto;
import com.anandham.foodmonitor.dto.FoodRecordDto;
import com.anandham.foodmonitor.dto.MemberDto;
import com.anandham.foodmonitor.dto.MemberSummaryDto;
import com.anandham.foodmonitor.dto.NotificationDto;
import com.anandham.foodmonitor.dto.UserProfileDto;
import com.anandham.foodmonitor.entity.AssignmentHistory;
import com.anandham.foodmonitor.entity.CleaningAssignment;
import com.anandham.foodmonitor.entity.CookingAssignment;
import com.anandham.foodmonitor.entity.FoodItem;
import com.anandham.foodmonitor.entity.FoodRecord;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.Notification;
import com.anandham.foodmonitor.entity.User;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class DtoMapper {

    public UserProfileDto toUserProfile(User user) {
        Member member = user.getMember();
        return new UserProfileDto(
                user.getId(),
                user.getUsername(),
                user.getRole().getName().name(),
                member != null ? member.getId() : null,
                member != null ? member.getMemberCode() : null,
                member != null ? member.getFullName() : user.getUsername(),
                member != null ? member.getPhoneNumber() : null);
    }

    public MemberSummaryDto toMemberSummary(Member member) {
        if (member == null) {
            return null;
        }
        return new MemberSummaryDto(
                member.getId(),
                member.getMemberCode(),
                member.getFullName(),
                member.getPhoneNumber(),
                member.getStatus());
    }

    public MemberDto toMemberDto(Member member, User linkedUser) {
        return new MemberDto(
                member.getId(),
                member.getMemberCode(),
                member.getFullName(),
                member.getPhoneNumber(),
                member.getRegistrationDate(),
                member.getStatus(),
                member.getDeactivatedAt(),
                linkedUser != null ? linkedUser.getUsername() : null,
                linkedUser != null);
    }

    public CookingAssignmentDto toCookingDto(CookingAssignment assignment) {
        List<CookingAssignmentDto.CookingSlotDto> slots = assignment.getMembers().stream()
                .map(slot -> new CookingAssignmentDto.CookingSlotDto(
                        slot.getSlotOrder(),
                        toMemberSummary(slot.getMember())))
                .toList();

        return new CookingAssignmentDto(
                assignment.getId(),
                assignment.getAssignmentDate(),
                assignment.getStatus(),
                assignment.getCompletedAt(),
                assignment.getNotes(),
                slots);
    }

    public CleaningAssignmentDto toCleaningDto(CleaningAssignment assignment) {
        return toCleaningDto(assignment, null);
    }

    public CleaningAssignmentDto toCleaningDto(CleaningAssignment assignment, String replacementSummary) {
        return new CleaningAssignmentDto(
                assignment.getId(),
                assignment.getAssignmentDate(),
                assignment.getStatus(),
                assignment.getCompletedAt(),
                assignment.getNotes(),
                toMemberSummary(assignment.getMember()),
                assignment.getRemovedAt(),
                assignment.getRemovedByUser() != null ? assignment.getRemovedByUser().getUsername() : null,
                assignment.getRemovalReason(),
                replacementSummary);
    }

    public FoodRecordDto toFoodRecordDto(FoodRecord record) {
        List<MemberSummaryDto> cooks = record.getCookingAssignment() == null
                ? List.of()
                : record.getCookingAssignment().getMembers().stream()
                        .map(slot -> toMemberSummary(slot.getMember()))
                        .toList();

        List<FoodRecordDto.FoodItemDto> items = record.getItems().stream()
                .map(this::toFoodItemDto)
                .toList();

        return new FoodRecordDto(
                record.getId(),
                record.getAssignmentDate(),
                record.getCookingAssignment() != null ? record.getCookingAssignment().getId() : null,
                record.getMealInfo(),
                record.getNotes(),
                toMemberSummary(record.getLastUpdatedByMember()),
                record.getUpdatedAt(),
                cooks,
                items);
    }

    public FoodRecordDto.FoodItemDto toFoodItemDto(FoodItem item) {
        return new FoodRecordDto.FoodItemDto(
                item.getId(),
                item.getItemName(),
                item.getQuantityOrPortion(),
                item.getNotes(),
                toMemberSummary(item.getAddedByMember()),
                item.getUpdatedAt());
    }

    public NotificationDto toNotificationDto(Notification notification) {
        return new NotificationDto(
                notification.getId(),
                notification.getRecipientMember().getId(),
                notification.getRecipientMember().getFullName(),
                notification.getRecipientPhone(),
                notification.getType(),
                notification.getChannel(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getReferenceDate(),
                notification.getDeliveryStatus(),
                notification.getProviderName(),
                notification.getErrorMessage(),
                notification.isRead(),
                notification.getSentAt(),
                notification.getCreatedAt());
    }

    public AssignmentHistoryDto toHistoryDto(AssignmentHistory history) {
        return new AssignmentHistoryDto(
                history.getId(),
                history.getAssignmentType(),
                history.getAssignmentDate(),
                toMemberSummary(history.getMember()),
                history.getAction(),
                history.getPerformedByUser() != null ? history.getPerformedByUser().getUsername() : null,
                history.getDetails(),
                history.getCreatedAt());
    }
}
