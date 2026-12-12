package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.CookingAssignmentDto;
import com.anandham.foodmonitor.dto.GenerateScheduleRequest;
import com.anandham.foodmonitor.dto.ManualBulkCookingAssignmentRequest;
import com.anandham.foodmonitor.dto.ManualCookingAssignmentRequest;
import com.anandham.foodmonitor.dto.ReassignCookRequest;
import com.anandham.foodmonitor.dto.ScheduleGenerationResponse;
import com.anandham.foodmonitor.dto.UpdateAssignmentStatusRequest;
import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.CleaningAssignment;
import com.anandham.foodmonitor.entity.CookingAssignment;
import com.anandham.foodmonitor.entity.CookingAssignmentMember;
import com.anandham.foodmonitor.entity.FoodRecord;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.exception.BadRequestException;
import com.anandham.foodmonitor.exception.BusinessConflictException;
import com.anandham.foodmonitor.exception.ResourceNotFoundException;
import com.anandham.foodmonitor.repository.CleaningAssignmentRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentRepository;
import com.anandham.foodmonitor.repository.FoodRecordRepository;
import com.anandham.foodmonitor.repository.MemberRepository;
import com.anandham.foodmonitor.security.CurrentUserService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CookingRotationService {

    private static final long COOKING_LOCK_KEY = 420101L;

    private final CookingAssignmentRepository cookingAssignmentRepository;
    private final CleaningAssignmentRepository cleaningAssignmentRepository;
    private final FoodRecordRepository foodRecordRepository;
    private final MemberRepository memberRepository;
    private final AdvisoryLockService advisoryLockService;
    private final RotationCycleService rotationCycleService;
    private final HistoryService historyService;
    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;
    private final DtoMapper dtoMapper;

    public CookingRotationService(
            CookingAssignmentRepository cookingAssignmentRepository,
            CleaningAssignmentRepository cleaningAssignmentRepository,
            FoodRecordRepository foodRecordRepository,
            MemberRepository memberRepository,
            AdvisoryLockService advisoryLockService,
            RotationCycleService rotationCycleService,
            HistoryService historyService,
            NotificationService notificationService,
            CurrentUserService currentUserService,
            DtoMapper dtoMapper) {
        this.cookingAssignmentRepository = cookingAssignmentRepository;
        this.cleaningAssignmentRepository = cleaningAssignmentRepository;
        this.foodRecordRepository = foodRecordRepository;
        this.memberRepository = memberRepository;
        this.advisoryLockService = advisoryLockService;
        this.rotationCycleService = rotationCycleService;
        this.historyService = historyService;
        this.notificationService = notificationService;
        this.currentUserService = currentUserService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public List<CookingAssignmentDto> getAssignments(LocalDate fromDate, LocalDate toDate) {
        LocalDate start = fromDate != null ? fromDate : LocalDate.now().minusDays(7);
        LocalDate end = toDate != null ? toDate : start.plusDays(14);
        return cookingAssignmentRepository.findByAssignmentDateBetweenOrderByAssignmentDateAsc(start, end)
                .stream()
                .map(dtoMapper::toCookingDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CookingAssignmentDto getTodayAssignment() {
        return cookingAssignmentRepository.findByAssignmentDate(LocalDate.now())
                .map(dtoMapper::toCookingDto)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<CookingAssignmentDto> getMyAssignments() {
        User current = currentUserService.requireCurrentUser();
        if (current.getMember() == null) {
            return List.of();
        }
        return cookingAssignmentRepository.findByMemberIdOrderByDateDesc(current.getMember().getId())
                .stream()
                .map(dtoMapper::toCookingDto)
                .toList();
    }

    @Transactional
    public ScheduleGenerationResponse<CookingAssignmentDto> generateSchedule(GenerateScheduleRequest request) {
        validateDateRange(request.startDate(), request.endDate());
        advisoryLockService.acquireTransactionLock(COOKING_LOCK_KEY);

        User currentUser = currentUserService.requireCurrentUser();
        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        if (activeMembers.size() < 2) {
            throw new BusinessConflictException(
                    "At least 2 active members are required to generate cooking assignments");
        }

        return generateForRangeInternal(
                request.startDate(),
                request.endDate(),
                request.allowSameDayOverlap(),
                currentUser,
                activeMembers,
                "Assigned to cooking");
    }

    private ScheduleGenerationResponse<CookingAssignmentDto> generateForRangeInternal(
            LocalDate startDate,
            LocalDate endDate,
            boolean allowSameDayOverlap,
            User currentUser,
            List<Member> activeMembers,
            String historyPrefix) {
        RotationCycleService.CycleTracker tracker = rotationCycleService.loadTracker(AssignmentType.COOKING, activeMembers);
        List<LocalDate> skippedDates = new ArrayList<>();
        List<CookingAssignmentDto> createdDtos = new ArrayList<>();

        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            if (cookingAssignmentRepository.findByAssignmentDate(date).isPresent()) {
                skippedDates.add(date);
                continue;
            }

            Long cleaningMemberId = cleaningAssignmentRepository.findByAssignmentDate(date)
                    .map(ca -> ca.getMember().getId())
                    .orElse(null);

            List<Member> eligible = activeMembers.stream()
                    .filter(m -> !m.getId().equals(cleaningMemberId))
                    .toList();

            if (eligible.size() < 2) {
                if (allowSameDayOverlap && activeMembers.size() >= 2) {
                    eligible = activeMembers;
                } else {
                    throw new BusinessConflictException(
                            "Insufficient eligible active members for cooking on " + date
                                    + " (need 2 non-cleaning active members, found " + eligible.size() + ")");
                }
            }

            Set<Long> selectedToday = new HashSet<>();
            Member cook1 = rotationCycleService.pickNextMember(tracker, activeMembers, eligible, selectedToday);
            selectedToday.add(cook1.getId());
            Member cook2 = rotationCycleService.pickNextMember(tracker, activeMembers, eligible, selectedToday);

            CookingAssignment assignment = new CookingAssignment();
            assignment.setAssignmentDate(date);
            assignment.setStatus(AssignmentStatus.PENDING);
            assignment.setCreatedByUser(currentUser);
            assignment.addMemberSlot(cook1, (short) 1);
            assignment.addMemberSlot(cook2, (short) 2);

            CookingAssignment saved = cookingAssignmentRepository.save(assignment);

            historyService.record(
                    AssignmentType.COOKING,
                    date,
                    cook1,
                    "ASSIGNED",
                    currentUser,
                    historyPrefix + " (Slot 1) with partner " + cook2.getFullName());
            historyService.record(
                    AssignmentType.COOKING,
                    date,
                    cook2,
                    "ASSIGNED",
                    currentUser,
                    historyPrefix + " (Slot 2) with partner " + cook1.getFullName());

            notificationService.notifyCookingAssigned(cook1, cook2, date);
            notificationService.notifyCookingAssigned(cook2, cook1, date);

            createdDtos.add(dtoMapper.toCookingDto(saved));
        }

        return new ScheduleGenerationResponse<>(createdDtos.size(), skippedDates.size(), skippedDates, createdDtos);
    }

    @Transactional
    public CookingAssignmentDto assignManual(ManualCookingAssignmentRequest request) {
        advisoryLockService.acquireTransactionLock(COOKING_LOCK_KEY);
        User currentUser = currentUserService.requireCurrentUser();
        return assignManualSingleInternal(request, currentUser);
    }

    @Transactional
    public List<CookingAssignmentDto> assignManualBulk(ManualBulkCookingAssignmentRequest request) {
        advisoryLockService.acquireTransactionLock(COOKING_LOCK_KEY);
        User currentUser = currentUserService.requireCurrentUser();

        Set<LocalDate> seenDates = new HashSet<>();
        List<CookingAssignmentDto> results = new ArrayList<>(request.entries().size());
        for (ManualCookingAssignmentRequest entry : request.entries()) {
            if (!seenDates.add(entry.assignmentDate())) {
                throw new BadRequestException("Duplicate cooking date in request: " + entry.assignmentDate());
            }
            results.add(assignManualSingleInternal(entry, currentUser));
        }
        return results;
    }

    private CookingAssignmentDto assignManualSingleInternal(
            ManualCookingAssignmentRequest request,
            User currentUser) {
        LocalDate date = request.assignmentDate();
        Set<Long> uniqueIds = new HashSet<>();
        List<Member> selectedMembers = new ArrayList<>(request.memberIds().size());
        for (Long memberId : request.memberIds()) {
            if (!uniqueIds.add(memberId)) {
                throw new BadRequestException("Select distinct members for cooking on " + date);
            }
            Member member = memberRepository.findById(memberId)
                    .orElseThrow(() -> new ResourceNotFoundException("Selected cook member not found"));
            if (member.getStatus() != MemberStatus.ACTIVE) {
                throw new BusinessConflictException(
                        "Cannot assign inactive member " + member.getFullName() + " to cooking");
            }
            selectedMembers.add(member);
        }

        if (!request.allowSameDayOverlap()) {
            CleaningAssignment sameDayCleaning = cleaningAssignmentRepository.findByAssignmentDate(date).orElse(null);
            if (sameDayCleaning != null && uniqueIds.contains(sameDayCleaning.getMember().getId())) {
                throw new BusinessConflictException(
                        sameDayCleaning.getMember().getFullName()
                                + " is already assigned to kitchen cleaning on " + date
                                + ". Choose another cook or allow same-day overlap.");
            }
        }

        String trimmedNotes = null;
        if (request.notes() != null) {
            String trimmed = request.notes().trim();
            trimmedNotes = trimmed.isEmpty() ? null : trimmed;
        }

        CookingAssignment existing = cookingAssignmentRepository.findByAssignmentDate(date).orElse(null);
        Instant now = Instant.now();

        if (existing != null) {
            CookingAssignment locked = cookingAssignmentRepository.findByIdForUpdate(existing.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Cooking assignment not found"));
            if (locked.getStatus() == AssignmentStatus.COMPLETED) {
                throw new BusinessConflictException(
                        "Cooking duty on " + date + " is already COMPLETED. Revert status to PENDING before modifying.");
            }

            List<Member> previousMembers = locked.getMembers().stream()
                    .map(CookingAssignmentMember::getMember)
                    .toList();
            Set<Long> previousIds = previousMembers.stream().map(Member::getId).collect(Collectors.toSet());

            locked.getMembers().clear();
            cookingAssignmentRepository.saveAndFlush(locked);

            for (int i = 0; i < selectedMembers.size(); i++) {
                locked.addMemberSlot(selectedMembers.get(i), (short) (i + 1));
            }
            if (request.notes() != null) {
                locked.setNotes(trimmedNotes);
            }

            CookingAssignment saved = cookingAssignmentRepository.save(locked);

            for (Member prev : previousMembers) {
                if (!uniqueIds.contains(prev.getId())) {
                    historyService.record(
                            AssignmentType.COOKING,
                            date,
                            prev,
                            "MANUALLY_REMOVED",
                            currentUser,
                            "Removed from manual cooking schedule update by admin '"
                                    + currentUser.getUsername() + "' at " + now);
                    notificationService.notifyAssignmentChanged(
                            prev,
                            "Cooking",
                            date,
                            "You were removed from kitchen cooking duty on " + date + " by admin update.");
                }
            }

            for (int i = 0; i < selectedMembers.size(); i++) {
                Member assigned = selectedMembers.get(i);
                String partners = formatOtherNames(assigned, selectedMembers);
                historyService.record(
                        AssignmentType.COOKING,
                        date,
                        assigned,
                        previousIds.contains(assigned.getId()) ? "MANUALLY_UPDATED" : "MANUALLY_ASSIGNED",
                        currentUser,
                        "Manually assigned to cooking (Slot " + (i + 1) + ")"
                                + (partners.isEmpty() ? "" : " with " + partners)
                                + " by admin '" + currentUser.getUsername() + "'");
                if (!previousIds.contains(assigned.getId())) {
                    notificationService.notifyCookingAssigned(assigned, selectedMembers, date);
                }
            }

            List<Member> newlyAddedCooks = selectedMembers.stream()
                    .filter(m -> !previousIds.contains(m.getId()))
                    .toList();
            if (!newlyAddedCooks.isEmpty()) {
                List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
                rotationCycleService.recordCookingAssignments(activeMembers, newlyAddedCooks);
            }

            return dtoMapper.toCookingDto(saved);
        }

        CookingAssignment assignment = new CookingAssignment();
        assignment.setAssignmentDate(date);
        assignment.setStatus(AssignmentStatus.PENDING);
        assignment.setCreatedByUser(currentUser);
        assignment.setNotes(trimmedNotes);
        for (int i = 0; i < selectedMembers.size(); i++) {
            assignment.addMemberSlot(selectedMembers.get(i), (short) (i + 1));
        }

        CookingAssignment saved = cookingAssignmentRepository.save(assignment);

        for (int i = 0; i < selectedMembers.size(); i++) {
            Member assigned = selectedMembers.get(i);
            String partners = formatOtherNames(assigned, selectedMembers);
            historyService.record(
                    AssignmentType.COOKING,
                    date,
                    assigned,
                    "MANUALLY_ASSIGNED",
                    currentUser,
                    "Manually assigned to cooking (Slot " + (i + 1) + ")"
                            + (partners.isEmpty() ? "" : " with " + partners)
                            + " by admin '" + currentUser.getUsername() + "'");
            notificationService.notifyCookingAssigned(assigned, selectedMembers, date);
        }

        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        rotationCycleService.recordCookingAssignments(activeMembers, selectedMembers);

        return dtoMapper.toCookingDto(saved);
    }

    private String formatOtherNames(Member self, List<Member> members) {
        return members.stream()
                .filter(m -> !m.getId().equals(self.getId()))
                .map(Member::getFullName)
                .collect(Collectors.joining(" & "));
    }

    @Transactional
    public CookingAssignmentDto reassignCook(Long assignmentId, ReassignCookRequest request) {
        User currentUser = currentUserService.requireCurrentUser();
        CookingAssignment assignment = cookingAssignmentRepository.findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Cooking assignment not found"));

        Member newMember = memberRepository.findById(request.newMemberId())
                .orElseThrow(() -> new ResourceNotFoundException("Target member not found"));
        if (newMember.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessConflictException("Cannot assign an inactive member");
        }

        CookingAssignmentMember targetSlot = assignment.getMembers().stream()
                .filter(slot -> slot.getSlotOrder() == request.slotOrder())
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Invalid cooking slot order"));

        boolean alreadyInOtherSlot = assignment.getMembers().stream()
                .anyMatch(slot -> slot.getSlotOrder() != request.slotOrder()
                        && slot.getMember().getId().equals(newMember.getId()));
        if (alreadyInOtherSlot) {
            throw new BusinessConflictException("Member is already assigned to the other cooking slot on this date");
        }

        Member previousMember = targetSlot.getMember();
        if (previousMember.getId().equals(newMember.getId())) {
            throw new BusinessConflictException(
                    "Select a different active member to replace " + previousMember.getFullName());
        }

        targetSlot.setMember(newMember);
        CookingAssignment saved = cookingAssignmentRepository.save(assignment);

        Instant changedAt = Instant.now();
        String reason = request.reason().trim();

        historyService.record(
                AssignmentType.COOKING,
                saved.getAssignmentDate(),
                previousMember,
                "REASSIGNED_FROM",
                currentUser,
                "Replaced by " + newMember.getFullName() + " by admin '" + currentUser.getUsername()
                        + "' at " + changedAt + ". Reason: " + reason);
        historyService.record(
                AssignmentType.COOKING,
                saved.getAssignmentDate(),
                newMember,
                "REASSIGNED_TO",
                currentUser,
                "Replaced " + previousMember.getFullName() + " by admin '" + currentUser.getUsername()
                        + "' at " + changedAt + ". Reason: " + reason);

        notificationService.notifyAssignmentChanged(
                previousMember,
                "Cooking",
                saved.getAssignmentDate(),
                "Your cooking duty on " + saved.getAssignmentDate() + " was reassigned to " + newMember.getFullName() + ".");

        String partners = formatOtherNames(
                newMember,
                saved.getMembers().stream().map(CookingAssignmentMember::getMember).toList());
        String partnerText = partners.isEmpty() ? "" : " with partner " + partners;
        notificationService.notifyAssignmentChanged(
                newMember,
                "Cooking",
                saved.getAssignmentDate(),
                "You have been assigned to cooking duty on " + saved.getAssignmentDate() + partnerText + ".");

        return dtoMapper.toCookingDto(saved);
    }

    @Transactional
    public CookingAssignmentDto updateStatus(Long assignmentId, UpdateAssignmentStatusRequest request) {
        if (request.status() == AssignmentStatus.COMPLETED) {
            advisoryLockService.acquireTransactionLock(COOKING_LOCK_KEY);
        }
        User currentUser = currentUserService.requireCurrentUser();
        CookingAssignment assignment = cookingAssignmentRepository.findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Cooking assignment not found"));

        boolean isAdmin = currentUserService.isAdmin(currentUser);
        boolean isAssignedCook = currentUser.getMember() != null && assignment.getMembers().stream()
                .anyMatch(slot -> slot.getMember().getId().equals(currentUser.getMember().getId()));
        if (!isAdmin && !isAssignedCook) {
            throw new AccessDeniedException("Only an admin or assigned cook can update this cooking status");
        }

        AssignmentStatus previousStatus = assignment.getStatus();
        AssignmentStatus requestedStatus = request.status();
        if (requestedStatus == AssignmentStatus.REMOVED) {
            throw new BadRequestException("Cooking assignments cannot use REMOVED status");
        }

        if (!isAdmin) {
            if (previousStatus == AssignmentStatus.COMPLETED && requestedStatus == AssignmentStatus.PENDING) {
                throw new AccessDeniedException("Completed cooking tasks can only be reversed by an admin");
            }
            if (previousStatus == AssignmentStatus.COMPLETED && requestedStatus == AssignmentStatus.COMPLETED) {
                throw new BusinessConflictException("This cooking assignment is already marked completed");
            }
            if (requestedStatus == AssignmentStatus.COMPLETED && !hasCompleteFoodDetails(assignment.getAssignmentDate())) {
                throw new BusinessConflictException(
                        "Please fill and save the Daily Food details (meal summary, item name, and quantity/portion) for "
                                + assignment.getAssignmentDate() + " before marking cooking as completed.");
            }
        }

        Instant actionTime = Instant.now();
        assignment.setStatus(requestedStatus);
        if (requestedStatus == AssignmentStatus.COMPLETED) {
            if (previousStatus != AssignmentStatus.COMPLETED) {
                assignment.setCompletedAt(actionTime);
                assignment.setCompletedByUser(currentUser);
            }
        } else {
            assignment.setCompletedAt(null);
            assignment.setCompletedByUser(null);
        }

        String trimmedNote = null;
        if (request.notes() != null) {
            String trimmed = request.notes().trim();
            trimmedNote = trimmed.isEmpty() ? null : trimmed;
            assignment.setNotes(trimmedNote);
        }

        CookingAssignment saved = cookingAssignmentRepository.save(assignment);

        String action;
        String detailPrefix;
        if (isAdmin && previousStatus == AssignmentStatus.COMPLETED && requestedStatus == AssignmentStatus.PENDING) {
            action = "REVERTED";
            detailPrefix = "Completion reversed to PENDING by admin '" + currentUser.getUsername() + "' at " + actionTime;
        } else if (isAdmin && previousStatus == AssignmentStatus.COMPLETED && requestedStatus == AssignmentStatus.COMPLETED) {
            action = "ADMIN_CORRECTED";
            detailPrefix = "Completed cooking task updated by admin '" + currentUser.getUsername() + "' at " + actionTime;
        } else if (requestedStatus == AssignmentStatus.COMPLETED) {
            action = "COMPLETED";
            detailPrefix = "Marked COMPLETED by '" + currentUser.getUsername() + "' at " + actionTime;
        } else {
            action = "STATUS_UPDATED";
            detailPrefix = "Status set to " + requestedStatus.name() + " by '" + currentUser.getUsername() + "' at " + actionTime;
        }
        String details = trimmedNote != null ? detailPrefix + ". Notes: " + trimmedNote : detailPrefix;

        for (CookingAssignmentMember slot : saved.getMembers()) {
            historyService.record(
                    AssignmentType.COOKING,
                    saved.getAssignmentDate(),
                    slot.getMember(),
                    action,
                    currentUser,
                    details);
        }

        if (requestedStatus == AssignmentStatus.COMPLETED && previousStatus != AssignmentStatus.COMPLETED) {
            cookingAssignmentRepository.flush();
            autoContinueNextCycleIfAllCompleted(saved, currentUser);
        }

        return dtoMapper.toCookingDto(saved);
    }

    private boolean hasCompleteFoodDetails(LocalDate date) {
        FoodRecord foodRecord = foodRecordRepository.findByAssignmentDate(date).orElse(null);
        if (foodRecord == null
                || foodRecord.getMealInfo() == null
                || foodRecord.getMealInfo().trim().isEmpty()
                || foodRecord.getItems() == null
                || foodRecord.getItems().isEmpty()) {
            return false;
        }
        return foodRecord.getItems().stream().allMatch(item ->
                item.getItemName() != null && !item.getItemName().trim().isEmpty()
                        && item.getQuantityOrPortion() != null && !item.getQuantityOrPortion().trim().isEmpty());
    }

    private void autoContinueNextCycleIfAllCompleted(CookingAssignment completedAssignment, User triggeringUser) {
        long remainingPending = cookingAssignmentRepository.countByStatus(AssignmentStatus.PENDING);
        if (remainingPending > 0) {
            return;
        }

        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        if (activeMembers.size() < 2) {
            return;
        }

        LocalDate today = LocalDate.now();
        LocalDate latestDate = cookingAssignmentRepository.findMaxAssignmentDate()
                .orElse(completedAssignment.getAssignmentDate());
        LocalDate nextStartDate = latestDate.plusDays(1).isBefore(today) ? today : latestDate.plusDays(1);
        long cycleDays = (activeMembers.size() + 1L) / 2L;
        LocalDate nextEndDate = nextStartDate.plusDays(cycleDays - 1L);

        generateForRangeInternal(
                nextStartDate,
                nextEndDate,
                true,
                triggeringUser,
                activeMembers,
                "Auto-assigned next cooking rotation cycle after all cooking duties completed");
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("End date cannot be before start date");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > 90) {
            throw new BadRequestException("Schedule generation range cannot exceed 90 days at once");
        }
    }
}
