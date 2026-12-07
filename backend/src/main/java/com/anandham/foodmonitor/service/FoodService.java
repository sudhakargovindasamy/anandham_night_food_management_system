package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.FoodRecordDto;
import com.anandham.foodmonitor.dto.UpsertFoodRecordRequest;
import com.anandham.foodmonitor.entity.CookingAssignment;
import com.anandham.foodmonitor.entity.FoodItem;
import com.anandham.foodmonitor.entity.FoodRecord;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.repository.CookingAssignmentRepository;
import com.anandham.foodmonitor.repository.FoodRecordRepository;
import com.anandham.foodmonitor.security.CurrentUserService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FoodService {

    private final FoodRecordRepository foodRecordRepository;
    private final CookingAssignmentRepository cookingAssignmentRepository;
    private final CurrentUserService currentUserService;
    private final DtoMapper dtoMapper;

    public FoodService(
            FoodRecordRepository foodRecordRepository,
            CookingAssignmentRepository cookingAssignmentRepository,
            CurrentUserService currentUserService,
            DtoMapper dtoMapper) {
        this.foodRecordRepository = foodRecordRepository;
        this.cookingAssignmentRepository = cookingAssignmentRepository;
        this.currentUserService = currentUserService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public FoodRecordDto getByDate(LocalDate date) {
        return foodRecordRepository.findByAssignmentDate(date)
                .map(this::toDtoWithCooks)
                .orElseGet(() -> buildEmptyRecordForDate(date));
    }

    @Transactional(readOnly = true)
    public List<FoodRecordDto> getByDateRange(LocalDate fromDate, LocalDate toDate) {
        LocalDate from = fromDate != null ? fromDate : LocalDate.now().minusDays(14);
        LocalDate to = toDate != null ? toDate : LocalDate.now().plusDays(14);
        List<FoodRecord> records = foodRecordRepository.findByAssignmentDateBetweenOrderByAssignmentDateDesc(from, to);
        boolean needsLookup = records.stream().anyMatch(r -> r.getCookingAssignment() == null);
        Map<LocalDate, CookingAssignment> cookingByDate = needsLookup
                ? cookingAssignmentRepository.findByAssignmentDateBetweenOrderByAssignmentDateAsc(from, to).stream()
                        .collect(Collectors.toMap(CookingAssignment::getAssignmentDate, Function.identity(), (a, b) -> a))
                : Map.of();
        return records.stream()
                .map(r -> r.getCookingAssignment() != null
                        ? dtoMapper.toFoodRecordDto(r)
                        : toDtoWithKnownCooking(r, cookingByDate.get(r.getAssignmentDate())))
                .toList();
    }

    public FoodRecordDto buildRecordDtoForDate(
            LocalDate date,
            FoodRecord existingRecord,
            CookingAssignment existingCooking) {
        if (existingRecord != null) {
            return existingRecord.getCookingAssignment() != null
                    ? dtoMapper.toFoodRecordDto(existingRecord)
                    : toDtoWithKnownCooking(existingRecord, existingCooking);
        }
        return toEmptyDtoWithCooking(date, existingCooking);
    }

    @Transactional
    public FoodRecordDto upsertFoodRecord(LocalDate date, UpsertFoodRecordRequest request) {
        User currentUser = currentUserService.requireCurrentUser();
        CookingAssignment cookingAssignment = cookingAssignmentRepository.findByAssignmentDate(date).orElse(null);

        boolean isAssignedCook = currentUser.getMember() != null
                && cookingAssignment != null
                && cookingAssignment.getMembers().stream()
                        .anyMatch(slot -> slot.getMember().getId().equals(currentUser.getMember().getId()));

        if (!currentUserService.isAdmin(currentUser) && !isAssignedCook) {
            throw new AccessDeniedException(
                    "Only an admin or a member assigned to cook on " + date + " can manage food items for this date");
        }

        FoodRecord record = foodRecordRepository.findByAssignmentDate(date).orElseGet(() -> {
            FoodRecord created = new FoodRecord();
            created.setAssignmentDate(date);
            return created;
        });

        record.setCookingAssignment(cookingAssignment);
        record.setMealInfo(trimToNull(request.mealInfo()));
        record.setNotes(trimToNull(request.notes()));

        Member actorMember = currentUser.getMember();
        if (actorMember != null) {
            record.setLastUpdatedByMember(actorMember);
        }

        record.getItems().clear();
        for (UpsertFoodRecordRequest.FoodItemInput input : request.items()) {
            FoodItem item = new FoodItem();
            item.setFoodRecord(record);
            item.setItemName(input.itemName().trim());
            item.setQuantityOrPortion(trimToNull(input.quantityOrPortion()));
            item.setNotes(trimToNull(input.notes()));
            item.setAddedByMember(actorMember);
            record.getItems().add(item);
        }

        return dtoMapper.toFoodRecordDto(foodRecordRepository.save(record));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private FoodRecordDto toDtoWithCooks(FoodRecord record) {
        if (record.getCookingAssignment() != null) {
            return dtoMapper.toFoodRecordDto(record);
        }
        CookingAssignment cooking = cookingAssignmentRepository.findByAssignmentDate(record.getAssignmentDate())
                .orElse(null);
        return toDtoWithKnownCooking(record, cooking);
    }

    private FoodRecordDto toDtoWithKnownCooking(FoodRecord record, CookingAssignment cooking) {
        return new FoodRecordDto(
                record.getId(),
                record.getAssignmentDate(),
                cooking != null ? cooking.getId() : null,
                record.getMealInfo(),
                record.getNotes(),
                dtoMapper.toMemberSummary(record.getLastUpdatedByMember()),
                record.getUpdatedAt(),
                cooking == null
                        ? List.of()
                        : cooking.getMembers().stream().map(s -> dtoMapper.toMemberSummary(s.getMember())).toList(),
                record.getItems().stream().map(dtoMapper::toFoodItemDto).toList());
    }

    private FoodRecordDto buildEmptyRecordForDate(LocalDate date) {
        CookingAssignment cooking = cookingAssignmentRepository.findByAssignmentDate(date).orElse(null);
        return toEmptyDtoWithCooking(date, cooking);
    }

    private FoodRecordDto toEmptyDtoWithCooking(LocalDate date, CookingAssignment cooking) {
        return new FoodRecordDto(
                null,
                date,
                cooking != null ? cooking.getId() : null,
                null,
                null,
                null,
                null,
                cooking == null
                        ? List.of()
                        : cooking.getMembers().stream().map(s -> dtoMapper.toMemberSummary(s.getMember())).toList(),
                List.of());
    }
}
