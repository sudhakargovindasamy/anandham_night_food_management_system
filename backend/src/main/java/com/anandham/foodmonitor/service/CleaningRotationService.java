package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.AutoGenerateCleaningRequest;
import com.anandham.foodmonitor.dto.CleaningAssignmentDto;
import com.anandham.foodmonitor.dto.CleaningSchedulePreviewDto;
import com.anandham.foodmonitor.dto.CleaningStartOption;
import com.anandham.foodmonitor.dto.GenerateScheduleRequest;
import com.anandham.foodmonitor.dto.ReassignCleanerRequest;
import com.anandham.foodmonitor.dto.RemoveCleaningAssignmentRequest;
import com.anandham.foodmonitor.dto.ScheduleGenerationResponse;
import com.anandham.foodmonitor.dto.UpdateAssignmentStatusRequest;
import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.CleaningAssignment;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.exception.BadRequestException;
import com.anandham.foodmonitor.exception.BusinessConflictException;
import com.anandham.foodmonitor.exception.ResourceNotFoundException;
import com.anandham.foodmonitor.repository.CleaningAssignmentRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentRepository;
import com.anandham.foodmonitor.repository.MemberRepository;
import com.anandham.foodmonitor.repository.RotationStateRepository;
import com.anandham.foodmonitor.security.CurrentUserService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CleaningRotationService {

    private static final long CLEANING_LOCK_KEY = 420102L;

    private final CleaningAssignmentRepository cleaningAssignmentRepository;
    private final CookingAssignmentRepository cookingAssignmentRepository;
    private final MemberRepository memberRepository;
    private final RotationStateRepository rotationStateRepository;
    private final AdvisoryLockService advisoryLockService;
    private final RotationCycleService rotationCycleService;
    private final HistoryService historyService;
    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;
    private final DtoMapper dtoMapper;

    public CleaningRotationService(
            CleaningAssignmentRepository cleaningAssignmentRepository,
            CookingAssignmentRepository cookingAssignmentRepository,
            MemberRepository memberRepository,
            RotationStateRepository rotationStateRepository,
            AdvisoryLockService advisoryLockService,
            RotationCycleService rotationCycleService,
            HistoryService historyService,
            NotificationService notificationService,
            CurrentUserService currentUserService,
            DtoMapper dtoMapper) {
        this.cleaningAssignmentRepository = cleaningAssignmentRepository;
        this.cookingAssignmentRepository = cookingAssignmentRepository;
        this.memberRepository = memberRepository;
        this.rotationStateRepository = rotationStateRepository;
        this.advisoryLockService = advisoryLockService;
        this.rotationCycleService = rotationCycleService;
        this.historyService = historyService;
        this.notificationService = notificationService;
        this.currentUserService = currentUserService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public List<CleaningAssignmentDto> getAssignments(LocalDate fromDate, LocalDate toDate) {
        LocalDate start = fromDate != null ? fromDate : LocalDate.now().minusDays(7);
        LocalDate end = toDate != null ? toDate : start.plusDays(45);
        List<CleaningAssignment> rows = cleaningAssignmentRepository
                .findByAssignmentDateBetweenAndStatusNotOrderByAssignmentDateAsc(
                        start, end, AssignmentStatus.REMOVED);
        return toCleaningDtosWithReplacementInfo(cleaningAssignmentRepository, dtoMapper, rows);
    }

    @Transactional(readOnly = true)
    public CleaningAssignmentDto getTodayAssignment() {
        return cleaningAssignmentRepository.findByAssignmentDate(LocalDate.now())
                .map(row -> toCleaningDtosWithReplacementInfo(
                        cleaningAssignmentRepository, dtoMapper, List.of(row)).get(0))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<CleaningAssignmentDto> getMyAssignments() {
        User current = currentUserService.requireCurrentUser();
        if (current.getMember() == null) {
            return List.of();
        }
        List<CleaningAssignment> rows = cleaningAssignmentRepository
                .findByMemberIdAndStatusNotOrderByAssignmentDateDesc(
                        current.getMember().getId(), AssignmentStatus.REMOVED);
        return toCleaningDtosWithReplacementInfo(cleaningAssignmentRepository, dtoMapper, rows);
    }

    @Transactional(readOnly = true)
    public CleaningSchedulePreviewDto getSchedulePreview() {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        long activeCount = memberRepository.countByStatus(MemberStatus.ACTIVE);
        CleaningAssignment todayEntity = cleaningAssignmentRepository.findByAssignmentDate(today).orElse(null);
        boolean todayCompleted = todayEntity != null && todayEntity.getStatus() == AssignmentStatus.COMPLETED;
        String todayStatus = todayEntity != null ? todayEntity.getStatus().name() : "UNSCHEDULED";
        String todayCleanerName = todayEntity != null ? todayEntity.getMember().getFullName() : null;
        long overduePendingCount = cleaningAssignmentRepository
                .countByAssignmentDateLessThanAndStatus(today, AssignmentStatus.PENDING);
        CleaningAssignment earliestOverdue = overduePendingCount > 0
                ? cleaningAssignmentRepository
                        .findFirstByAssignmentDateLessThanAndStatusOrderByAssignmentDateAsc(
                                today, AssignmentStatus.PENDING)
                        .orElse(null)
                : null;
        long futurePendingFromToday = cleaningAssignmentRepository
                .countByAssignmentDateGreaterThanEqualAndStatus(today, AssignmentStatus.PENDING);
        long futurePendingFromTomorrow = cleaningAssignmentRepository
                .countByAssignmentDateGreaterThanEqualAndStatus(tomorrow, AssignmentStatus.PENDING);

        return new CleaningSchedulePreviewDto(
                activeCount,
                (int) activeCount,
                today,
                tomorrow,
                todayCompleted,
                todayStatus,
                todayCleanerName,
                overduePendingCount,
                earliestOverdue != null ? earliestOverdue.getAssignmentDate() : null,
                earliestOverdue != null ? earliestOverdue.getMember().getFullName() : null,
                futurePendingFromToday,
                futurePendingFromTomorrow);
    }

    private void acquireCleaningScheduleLock() {
        advisoryLockService.acquireTransactionLock(CLEANING_LOCK_KEY);
        rotationStateRepository.findByAssignmentTypeForUpdate(AssignmentType.CLEANING);
    }

    @Transactional
    public ScheduleGenerationResponse<CleaningAssignmentDto> autoGenerateSchedule(
            AutoGenerateCleaningRequest request) {
        acquireCleaningScheduleLock();

        User currentUser = currentUserService.requireCurrentUser();
        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        if (activeMembers.isEmpty()) {
            throw new BusinessConflictException("At least 1 active member is required to generate cleaning assignments");
        }

        LocalDate today = LocalDate.now();
        cleaningAssignmentRepository
                .findFirstByAssignmentDateLessThanAndStatusOrderByAssignmentDateAsc(today, AssignmentStatus.PENDING)
                .ifPresent(overdue -> {
                    throw new BusinessConflictException(
                            "Overdue cleaning duty on " + overdue.getAssignmentDate() + " ("
                                    + overdue.getMember().getFullName()
                                    + ") must be completed first before generating a new schedule");
                });

        LocalDate startDate = request.startOption() == CleaningStartOption.TOMORROW
                ? today.plusDays(1)
                : today;
        LocalDate endDate = startDate.plusDays(activeMembers.size() - 1L);

        // Soft-remove future pending assignments from startDate onward while preserving completed records
        List<CleaningAssignment> futurePending = cleaningAssignmentRepository
                .findByAssignmentDateGreaterThanEqualAndStatusOrderByAssignmentDateAsc(
                        startDate, AssignmentStatus.PENDING);
        Instant resetTime = Instant.now();
        for (CleaningAssignment pending : futurePending) {
            softRemoveInternal(
                    pending,
                    currentUser,
                    resetTime,
                    "Replaced by admin cleaning schedule regeneration starting " + startDate,
                    "REGENERATED_RESET",
                    false);
        }
        if (!futurePending.isEmpty()) {
            cleaningAssignmentRepository.flush();
        }

        return generateForRangeInternal(
                startDate,
                endDate,
                request.allowSameDayOverlap(),
                currentUser,
                activeMembers,
                "Assigned to kitchen cleaning (generated by '" + currentUser.getUsername() + "')");
    }

    @Transactional
    public ScheduleGenerationResponse<CleaningAssignmentDto> generateSchedule(GenerateScheduleRequest request) {
        if (request.endDate().isBefore(request.startDate())) {
            throw new BadRequestException("End date cannot be before start date");
        }
        if (ChronoUnit.DAYS.between(request.startDate(), request.endDate()) > 90) {
            throw new BadRequestException("Schedule generation range cannot exceed 90 days at once");
        }

        acquireCleaningScheduleLock();

        User currentUser = currentUserService.requireCurrentUser();
        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        if (activeMembers.isEmpty()) {
            throw new BusinessConflictException("At least 1 active member is required to generate cleaning assignments");
        }

        return generateForRangeInternal(
                request.startDate(),
                request.endDate(),
                request.allowSameDayOverlap(),
                currentUser,
                activeMembers,
                "Assigned to kitchen cleaning");
    }

    @Transactional
    public void appendMemberToCleaningRotation(Member member) {
        if (member == null || member.getStatus() != MemberStatus.ACTIVE) {
            return;
        }
        acquireCleaningScheduleLock();

        if (cleaningAssignmentRepository.countByStatusNot(AssignmentStatus.REMOVED) == 0) {
            return;
        }
        if (cleaningAssignmentRepository.existsByMemberIdAndStatus(member.getId(), AssignmentStatus.PENDING)) {
            return;
        }

        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        LocalDate today = LocalDate.now();
        LocalDate latestDate = cleaningAssignmentRepository.findMaxActiveAssignmentDate()
                .orElse(today.minusDays(1));
        LocalDate nextDate = latestDate.plusDays(1).isBefore(today) ? today : latestDate.plusDays(1);

        User actor = currentUserService.requireCurrentUser();
        long assignedCycle = rotationCycleService.recordNewActiveMemberTurn(activeMembers, member);

        CleaningAssignment assignment = new CleaningAssignment();
        assignment.setAssignmentDate(nextDate);
        assignment.setMember(member);
        assignment.setStatus(AssignmentStatus.PENDING);
        assignment.setRotationCycle(assignedCycle);
        cleaningAssignmentRepository.save(assignment);

        historyService.record(
                AssignmentType.CLEANING,
                nextDate,
                member,
                "ASSIGNED",
                actor,
                "Automatically added at end of cleaning schedule upon activation by '" + actor.getUsername() + "'");
        notificationService.notifyCleaningAssigned(member, nextDate);
    }

    private ScheduleGenerationResponse<CleaningAssignmentDto> generateForRangeInternal(
            LocalDate startDate,
            LocalDate endDate,
            boolean allowSameDayOverlap,
            User currentUser,
            List<Member> activeMembers,
            String historyDetail) {
        RotationCycleService.CycleTracker tracker = rotationCycleService.loadTracker(
                AssignmentType.CLEANING, activeMembers);
        List<LocalDate> skippedDates = new ArrayList<>();
        List<CleaningAssignmentDto> createdDtos = new ArrayList<>();

        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            if (cleaningAssignmentRepository.findByAssignmentDate(date).isPresent()) {
                skippedDates.add(date);
                continue;
            }

            Set<Long> cookingIdsOnDate = cookingAssignmentRepository.findByAssignmentDate(date)
                    .map(ca -> ca.getMembers().stream().map(s -> s.getMember().getId()).collect(Collectors.toSet()))
                    .orElseGet(Set::of);

            List<Member> eligible = activeMembers.stream()
                    .filter(m -> !cookingIdsOnDate.contains(m.getId()))
                    .toList();

            if (eligible.isEmpty()) {
                if (allowSameDayOverlap) {
                    eligible = activeMembers;
                } else {
                    throw new BusinessConflictException(
                            "Insufficient eligible active members for cleaning on " + date
                                    + " (all active members are already assigned to cooking on this date)");
                }
            }

            RotationCycleService.PickedMember pick = rotationCycleService.pickNextAssignment(
                    tracker, activeMembers, eligible, Set.of());

            CleaningAssignment assignment = new CleaningAssignment();
            assignment.setAssignmentDate(date);
            assignment.setMember(pick.member());
            assignment.setStatus(AssignmentStatus.PENDING);
            assignment.setRotationCycle(pick.cycleNumber());

            CleaningAssignment saved = cleaningAssignmentRepository.save(assignment);

            historyService.record(
                    AssignmentType.CLEANING,
                    date,
                    pick.member(),
                    "ASSIGNED",
                    currentUser,
                    historyDetail);
            notificationService.notifyCleaningAssigned(pick.member(), date);

            createdDtos.add(dtoMapper.toCleaningDto(saved));
        }

        return new ScheduleGenerationResponse<>(createdDtos.size(), skippedDates.size(), skippedDates, createdDtos);
    }

    @Transactional
    public CleaningAssignmentDto removeAssignment(Long assignmentId, RemoveCleaningAssignmentRequest request) {
        acquireCleaningScheduleLock();

        User currentUser = currentUserService.requireCurrentUser();
        CleaningAssignment assignment = cleaningAssignmentRepository.findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Cleaning assignment not found"));

        if (assignment.getStatus() == AssignmentStatus.REMOVED) {
            throw new BusinessConflictException("This cleaning assignment has already been removed");
        }
        if (assignment.getStatus() == AssignmentStatus.COMPLETED) {
            throw new BusinessConflictException(
                    "Completed cleaning assignments are preserved in history. Revert status to PENDING before removing.");
        }

        Instant actionTime = Instant.now();
        String trimmedReason = request.reason().trim();
        Member originalMember = assignment.getMember();

        Member replacementMember = memberRepository.findById(request.replacementMemberId())
                .orElseThrow(() -> new ResourceNotFoundException("Replacement member not found"));
        if (replacementMember.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessConflictException("Cannot assign an inactive member as replacement");
        }
        if (originalMember.getId().equals(replacementMember.getId())) {
            throw new BusinessConflictException(
                    "Select a different active member to replace " + originalMember.getFullName());
        }

        CleaningAssignment counterpartRef = findCounterpartPendingAssignment(
                replacementMember.getId(), assignment.getAssignmentDate(), assignment.getId())
                .orElse(null);

        CleaningAssignment removed = softRemoveInternal(
                assignment,
                currentUser,
                actionTime,
                trimmedReason,
                "REMOVED",
                counterpartRef == null);

        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        long replacementCycle = rotationCycleService.recordCleaningReplacement(activeMembers, replacementMember);

        CleaningAssignment replacement = new CleaningAssignment();
        replacement.setAssignmentDate(removed.getAssignmentDate());
        replacement.setMember(replacementMember);
        replacement.setStatus(AssignmentStatus.PENDING);
        replacement.setRotationCycle(replacementCycle);
        if (counterpartRef != null) {
            replacement.setNotes("Swapped with " + originalMember.getFullName()
                    + " (" + originalMember.getMemberCode() + ") from " + counterpartRef.getAssignmentDate()
                    + ": " + trimmedReason + " (by " + currentUser.getUsername() + ")");
        }
        CleaningAssignment replacementSaved = cleaningAssignmentRepository.save(replacement);

        if (counterpartRef != null) {
            CleaningAssignment counterpart = cleaningAssignmentRepository.findByIdForUpdate(counterpartRef.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Target member's cleaning assignment not found"));
            Long counterpartCycle = counterpart.getRotationCycle();

            counterpart.setMember(originalMember);
            counterpart.setNotes("Swapped with " + replacementMember.getFullName()
                    + " (" + replacementMember.getMemberCode() + ") from " + replacementSaved.getAssignmentDate()
                    + ": " + trimmedReason + " (by " + currentUser.getUsername() + ")");

            CleaningAssignment savedCounterpart = cleaningAssignmentRepository.save(counterpart);
            cleaningAssignmentRepository.flush();

            rotationCycleService.releaseCleaningCycleSlot(replacementMember, counterpartCycle);
            long counterpartNewCycle = rotationCycleService.recordCleaningReplacement(activeMembers, originalMember);
            savedCounterpart.setRotationCycle(counterpartNewCycle);
            cleaningAssignmentRepository.save(savedCounterpart);

            historyService.record(
                    AssignmentType.CLEANING,
                    replacementSaved.getAssignmentDate(),
                    replacementMember,
                    "REASSIGNED_TO",
                    currentUser,
                    "Assigned to replace removed cleaner " + originalMember.getFullName()
                            + " (swapped with " + savedCounterpart.getAssignmentDate() + ") by admin '"
                            + currentUser.getUsername() + "' at " + actionTime + ". Reason: " + trimmedReason);
            historyService.record(
                    AssignmentType.CLEANING,
                    savedCounterpart.getAssignmentDate(),
                    replacementMember,
                    "REASSIGNED_FROM",
                    currentUser,
                    "Moved to " + replacementSaved.getAssignmentDate() + " replacing " + originalMember.getFullName()
                            + " by admin '" + currentUser.getUsername() + "' at " + actionTime + ". Reason: "
                            + trimmedReason);
            historyService.record(
                    AssignmentType.CLEANING,
                    savedCounterpart.getAssignmentDate(),
                    originalMember,
                    "REASSIGNED_TO",
                    currentUser,
                    "Moved from " + replacementSaved.getAssignmentDate() + " in exchange with "
                            + replacementMember.getFullName() + " by admin '" + currentUser.getUsername() + "' at "
                            + actionTime + ". Reason: " + trimmedReason);

            notificationService.notifyAssignmentChanged(
                    originalMember,
                    "Cleaning",
                    savedCounterpart.getAssignmentDate(),
                    "Your cleaning duty on " + replacementSaved.getAssignmentDate() + " was taken by "
                            + replacementMember.getFullName() + "; you are now assigned on "
                            + savedCounterpart.getAssignmentDate() + ".");
            notificationService.notifyAssignmentChanged(
                    replacementMember,
                    "Cleaning",
                    replacementSaved.getAssignmentDate(),
                    "Your cleaning duty on " + savedCounterpart.getAssignmentDate() + " was moved to "
                            + replacementSaved.getAssignmentDate() + " replacing " + originalMember.getFullName() + ".");

            return toCleaningDtosWithReplacementInfo(cleaningAssignmentRepository, dtoMapper, List.of(replacementSaved)).get(0);
        }

        historyService.record(
                AssignmentType.CLEANING,
                replacementSaved.getAssignmentDate(),
                replacementMember,
                "REASSIGNED_TO",
                currentUser,
                "Assigned to replace removed cleaner " + originalMember.getFullName() + " by admin '"
                        + currentUser.getUsername() + "' at " + actionTime + ". Reason: " + trimmedReason);

        notificationService.notifyAssignmentChanged(
                replacementMember,
                "Cleaning",
                replacementSaved.getAssignmentDate(),
                "You have been assigned to kitchen cleaning duty on " + replacementSaved.getAssignmentDate()
                        + " replacing " + originalMember.getFullName() + ".");

        return toCleaningDtosWithReplacementInfo(cleaningAssignmentRepository, dtoMapper, List.of(replacementSaved)).get(0);
    }

    public static List<CleaningAssignmentDto> toCleaningDtosWithReplacementInfo(
            CleaningAssignmentRepository cleaningAssignmentRepository,
            DtoMapper dtoMapper,
            List<CleaningAssignment> assignments) {
        if (assignments.isEmpty()) {
            return List.of();
        }
        Set<LocalDate> dates = assignments.stream()
                .map(CleaningAssignment::getAssignmentDate)
                .collect(Collectors.toSet());
        List<CleaningAssignment> removedRows = cleaningAssignmentRepository
                .findByAssignmentDateInAndStatusOrderByRemovedAtDescIdDesc(dates, AssignmentStatus.REMOVED);
        Map<LocalDate, CleaningAssignment> latestRemovalByDate = new HashMap<>();
        Set<LocalDate> handledDates = new HashSet<>();
        for (CleaningAssignment removed : removedRows) {
            LocalDate date = removed.getAssignmentDate();
            if (!handledDates.add(date)) {
                continue;
            }
            String reason = removed.getRemovalReason();
            if (reason != null && reason.startsWith("Replaced by admin cleaning schedule regeneration")) {
                continue;
            }
            latestRemovalByDate.put(date, removed);
        }

        List<CleaningAssignmentDto> dtos = new ArrayList<>(assignments.size());
        for (CleaningAssignment row : assignments) {
            String summary = null;
            CleaningAssignment removed = latestRemovalByDate.get(row.getAssignmentDate());
            if (removed != null && !removed.getMember().getId().equals(row.getMember().getId())) {
                if (row.getNotes() != null && row.getNotes().startsWith("Swapped with ")) {
                    summary = "Replaced " + removed.getMember().getFullName()
                            + " (" + removed.getMember().getMemberCode() + ") · "
                            + row.getNotes();
                } else {
                    String reason = removed.getRemovalReason() != null ? removed.getRemovalReason() : "Removed by admin";
                    String actor = removed.getRemovedByUser() != null
                            ? " (by " + removed.getRemovedByUser().getUsername() + ")"
                            : "";
                    summary = "Replaced " + removed.getMember().getFullName()
                            + " (" + removed.getMember().getMemberCode() + "): "
                            + reason + actor;
                }
            } else if (row.getNotes() != null
                    && (row.getNotes().startsWith("Replaced ") || row.getNotes().startsWith("Swapped with "))) {
                summary = row.getNotes();
            }
            dtos.add(dtoMapper.toCleaningDto(row, summary));
        }
        return dtos;
    }

    private CleaningAssignment softRemoveInternal(
            CleaningAssignment assignment,
            User actor,
            Instant removedAt,
            String reason,
            String historyAction,
            boolean notifyMember) {
        Member affectedMember = assignment.getMember();
        Long cycle = assignment.getRotationCycle();

        assignment.setStatus(AssignmentStatus.REMOVED);
        assignment.setRemovedAt(removedAt);
        assignment.setRemovedByUser(actor);
        assignment.setRemovalReason(reason);

        CleaningAssignment saved = cleaningAssignmentRepository.save(assignment);
        cleaningAssignmentRepository.flush();

        rotationCycleService.releaseCleaningCycleSlot(affectedMember, cycle);

        historyService.record(
                AssignmentType.CLEANING,
                saved.getAssignmentDate(),
                affectedMember,
                historyAction,
                actor,
                "Removed by admin '" + actor.getUsername() + "' at " + removedAt + ". Reason: " + reason);

        if (notifyMember) {
            notificationService.notifyAssignmentChanged(
                    affectedMember,
                    "Cleaning",
                    saved.getAssignmentDate(),
                    "Your kitchen cleaning duty on " + saved.getAssignmentDate() + " was removed. Reason: " + reason);
        }

        return saved;
    }

    private Optional<CleaningAssignment> findCounterpartPendingAssignment(
            Long targetMemberId,
            LocalDate currentDate,
            Long excludeAssignmentId) {
        return cleaningAssignmentRepository
                .findFirstByMemberIdAndStatusAndAssignmentDateGreaterThanOrderByAssignmentDateAsc(
                        targetMemberId, AssignmentStatus.PENDING, currentDate)
                .or(() -> cleaningAssignmentRepository
                        .findFirstByMemberIdAndStatusAndIdNotOrderByAssignmentDateAsc(
                                targetMemberId, AssignmentStatus.PENDING, excludeAssignmentId));
    }

    @Transactional
    public CleaningAssignmentDto reassignCleaner(Long assignmentId, ReassignCleanerRequest request) {
        acquireCleaningScheduleLock();

        User currentUser = currentUserService.requireCurrentUser();
        CleaningAssignment assignment = cleaningAssignmentRepository.findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Cleaning assignment not found"));

        if (assignment.getStatus() == AssignmentStatus.REMOVED) {
            throw new BusinessConflictException("Cannot reassign a removed cleaning assignment");
        }
        if (assignment.getStatus() == AssignmentStatus.COMPLETED) {
            throw new BusinessConflictException(
                    "Completed cleaning assignments cannot be reassigned; revert status to PENDING first");
        }

        Member newMember = memberRepository.findById(request.newMemberId())
                .orElseThrow(() -> new ResourceNotFoundException("Target member not found"));
        if (newMember.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessConflictException("Cannot assign an inactive member");
        }

        Member previousMember = assignment.getMember();
        if (previousMember.getId().equals(newMember.getId())) {
            throw new BusinessConflictException(
                    "Select a different active member to replace " + previousMember.getFullName());
        }

        Instant changedAt = Instant.now();
        String reason = request.reason().trim();
        Long previousCycle = assignment.getRotationCycle();

        CleaningAssignment counterpartRef = findCounterpartPendingAssignment(
                newMember.getId(), assignment.getAssignmentDate(), assignment.getId())
                .orElse(null);

        if (counterpartRef != null) {
            CleaningAssignment counterpart = cleaningAssignmentRepository.findByIdForUpdate(counterpartRef.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Target member's cleaning assignment not found"));
            Long counterpartCycle = counterpart.getRotationCycle();

            assignment.setMember(newMember);
            counterpart.setMember(previousMember);

            String primarySwapNote = "Swapped with " + previousMember.getFullName()
                    + " (" + previousMember.getMemberCode() + ") from " + counterpart.getAssignmentDate()
                    + ": " + reason + " (by " + currentUser.getUsername() + ")";
            String counterpartSwapNote = "Swapped with " + newMember.getFullName()
                    + " (" + newMember.getMemberCode() + ") from " + assignment.getAssignmentDate()
                    + ": " + reason + " (by " + currentUser.getUsername() + ")";

            assignment.setNotes(primarySwapNote);
            counterpart.setNotes(counterpartSwapNote);

            CleaningAssignment saved = cleaningAssignmentRepository.save(assignment);
            CleaningAssignment savedCounterpart = cleaningAssignmentRepository.save(counterpart);
            cleaningAssignmentRepository.flush();

            rotationCycleService.releaseCleaningCycleSlot(previousMember, previousCycle);
            rotationCycleService.releaseCleaningCycleSlot(newMember, counterpartCycle);
            List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
            long primaryNewCycle = rotationCycleService.recordCleaningReplacement(activeMembers, newMember);
            long counterpartNewCycle = rotationCycleService.recordCleaningReplacement(activeMembers, previousMember);
            saved.setRotationCycle(primaryNewCycle);
            savedCounterpart.setRotationCycle(counterpartNewCycle);
            saved = cleaningAssignmentRepository.save(saved);
            cleaningAssignmentRepository.save(savedCounterpart);

            historyService.record(
                    AssignmentType.CLEANING,
                    saved.getAssignmentDate(),
                    previousMember,
                    "REASSIGNED_FROM",
                    currentUser,
                    "Swapped with " + newMember.getFullName() + " (moved to " + savedCounterpart.getAssignmentDate()
                            + ") by admin '" + currentUser.getUsername() + "' at " + changedAt + ". Reason: " + reason);
            historyService.record(
                    AssignmentType.CLEANING,
                    saved.getAssignmentDate(),
                    newMember,
                    "REASSIGNED_TO",
                    currentUser,
                    "Swapped from " + savedCounterpart.getAssignmentDate() + " replacing " + previousMember.getFullName()
                            + " by admin '" + currentUser.getUsername() + "' at " + changedAt + ". Reason: " + reason);
            historyService.record(
                    AssignmentType.CLEANING,
                    savedCounterpart.getAssignmentDate(),
                    newMember,
                    "REASSIGNED_FROM",
                    currentUser,
                    "Moved to " + saved.getAssignmentDate() + " in exchange with " + previousMember.getFullName()
                            + " by admin '" + currentUser.getUsername() + "' at " + changedAt + ". Reason: " + reason);
            historyService.record(
                    AssignmentType.CLEANING,
                    savedCounterpart.getAssignmentDate(),
                    previousMember,
                    "REASSIGNED_TO",
                    currentUser,
                    "Exchanged from " + saved.getAssignmentDate() + " taking " + newMember.getFullName()
                            + "'s cleaning shift by admin '" + currentUser.getUsername() + "' at " + changedAt
                            + ". Reason: " + reason);

            notificationService.notifyAssignmentChanged(
                    previousMember,
                    "Cleaning",
                    saved.getAssignmentDate(),
                    "Your cleaning duty on " + saved.getAssignmentDate() + " was swapped with "
                            + newMember.getFullName() + "; you are now assigned on "
                            + savedCounterpart.getAssignmentDate() + ".");
            notificationService.notifyAssignmentChanged(
                    newMember,
                    "Cleaning",
                    saved.getAssignmentDate(),
                    "Your cleaning duty on " + savedCounterpart.getAssignmentDate() + " was swapped to "
                            + saved.getAssignmentDate() + " replacing " + previousMember.getFullName() + ".");

            return toCleaningDtosWithReplacementInfo(cleaningAssignmentRepository, dtoMapper, List.of(saved)).get(0);
        }

        assignment.setMember(newMember);
        String reassignSummary = "Replaced " + previousMember.getFullName()
                + " (" + previousMember.getMemberCode() + "): " + reason
                + " (by " + currentUser.getUsername() + ")";
        if (assignment.getNotes() == null || assignment.getNotes().isBlank()
                || assignment.getNotes().startsWith("Replaced ")
                || assignment.getNotes().startsWith("Swapped with ")) {
            assignment.setNotes(reassignSummary);
        }
        CleaningAssignment saved = cleaningAssignmentRepository.save(assignment);
        cleaningAssignmentRepository.flush();

        rotationCycleService.releaseCleaningCycleSlot(previousMember, previousCycle);
        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        long newCycle = rotationCycleService.recordCleaningReplacement(activeMembers, newMember);
        saved.setRotationCycle(newCycle);
        saved = cleaningAssignmentRepository.save(saved);

        historyService.record(
                AssignmentType.CLEANING,
                saved.getAssignmentDate(),
                previousMember,
                "REASSIGNED_FROM",
                currentUser,
                "Replaced by " + newMember.getFullName() + " by admin '" + currentUser.getUsername()
                        + "' at " + changedAt + ". Reason: " + reason);
        historyService.record(
                AssignmentType.CLEANING,
                saved.getAssignmentDate(),
                newMember,
                "REASSIGNED_TO",
                currentUser,
                "Replaced " + previousMember.getFullName() + " by admin '" + currentUser.getUsername()
                        + "' at " + changedAt + ". Reason: " + reason);

        notificationService.notifyAssignmentChanged(
                previousMember,
                "Cleaning",
                saved.getAssignmentDate(),
                "Your cleaning duty on " + saved.getAssignmentDate() + " was reassigned to " + newMember.getFullName() + ".");
        notificationService.notifyAssignmentChanged(
                newMember,
                "Cleaning",
                saved.getAssignmentDate(),
                "You have been assigned to kitchen cleaning duty on " + saved.getAssignmentDate() + ".");

        return toCleaningDtosWithReplacementInfo(cleaningAssignmentRepository, dtoMapper, List.of(saved)).get(0);
    }

    @Transactional
    public CleaningAssignmentDto updateStatus(Long assignmentId, UpdateAssignmentStatusRequest request) {
        if (request.status() == AssignmentStatus.COMPLETED) {
            acquireCleaningScheduleLock();
        }
        User currentUser = currentUserService.requireCurrentUser();
        CleaningAssignment assignment = cleaningAssignmentRepository.findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Cleaning assignment not found"));

        if (assignment.getStatus() == AssignmentStatus.REMOVED) {
            throw new BusinessConflictException("Removed cleaning assignment status cannot be updated");
        }

        boolean isAdmin = currentUserService.isAdmin(currentUser);
        boolean isOwner = currentUser.getMember() != null
                && assignment.getMember().getId().equals(currentUser.getMember().getId());
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("Only an admin or the assigned cleaner can update this cleaning status");
        }

        AssignmentStatus previousStatus = assignment.getStatus();
        AssignmentStatus requestedStatus = request.status();
        if (requestedStatus == AssignmentStatus.REMOVED) {
            throw new BadRequestException("Use the remove endpoint to remove a cleaning assignment");
        }

        if (!isAdmin) {
            if (previousStatus == AssignmentStatus.COMPLETED && requestedStatus == AssignmentStatus.PENDING) {
                throw new AccessDeniedException("Completed cleaning tasks can only be reversed by an admin");
            }
            if (previousStatus == AssignmentStatus.COMPLETED && requestedStatus == AssignmentStatus.COMPLETED) {
                throw new BusinessConflictException("This cleaning assignment is already marked completed");
            }
        }

        if (requestedStatus == AssignmentStatus.COMPLETED && previousStatus != AssignmentStatus.COMPLETED) {
            cleaningAssignmentRepository
                    .findFirstByAssignmentDateLessThanAndStatusOrderByAssignmentDateAsc(
                            assignment.getAssignmentDate(), AssignmentStatus.PENDING)
                    .ifPresent(earlierPending -> {
                        throw new BusinessConflictException(
                                "Cleaning duty on " + earlierPending.getAssignmentDate() + " ("
                                        + earlierPending.getMember().getFullName()
                                        + ") must be completed or reassigned first before completing later dates");
                    });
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

        CleaningAssignment saved = cleaningAssignmentRepository.save(assignment);

        String action;
        String detailPrefix;
        if (isAdmin && previousStatus == AssignmentStatus.COMPLETED && requestedStatus == AssignmentStatus.PENDING) {
            action = "REVERTED";
            detailPrefix = "Completion reversed to PENDING by admin '" + currentUser.getUsername() + "' at " + actionTime;
        } else if (isAdmin && previousStatus == AssignmentStatus.COMPLETED && requestedStatus == AssignmentStatus.COMPLETED) {
            action = "ADMIN_CORRECTED";
            detailPrefix = "Completed cleaning task updated by admin '" + currentUser.getUsername() + "' at " + actionTime;
        } else if (requestedStatus == AssignmentStatus.COMPLETED) {
            action = "COMPLETED";
            detailPrefix = "Marked COMPLETED by '" + currentUser.getUsername() + "' at " + actionTime;
        } else {
            action = "STATUS_UPDATED";
            detailPrefix = "Status set to " + requestedStatus.name() + " by '" + currentUser.getUsername() + "' at " + actionTime;
        }
        String details = trimmedNote != null ? detailPrefix + ". Notes: " + trimmedNote : detailPrefix;

        historyService.record(
                AssignmentType.CLEANING,
                saved.getAssignmentDate(),
                saved.getMember(),
                action,
                currentUser,
                details);

        if (requestedStatus == AssignmentStatus.COMPLETED && previousStatus != AssignmentStatus.COMPLETED) {
            cleaningAssignmentRepository.flush();
            autoContinueNextCycleIfAllCompleted(saved, currentUser);
        }

        return dtoMapper.toCleaningDto(saved);
    }

    private void autoContinueNextCycleIfAllCompleted(CleaningAssignment completedAssignment, User triggeringUser) {
        long remainingPending = cleaningAssignmentRepository.countByStatus(AssignmentStatus.PENDING);
        if (remainingPending > 0) {
            return;
        }

        List<Member> activeMembers = memberRepository.findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus.ACTIVE);
        if (activeMembers.isEmpty()) {
            return;
        }

        LocalDate today = LocalDate.now();
        LocalDate latestDate = cleaningAssignmentRepository.findMaxActiveAssignmentDate()
                .orElse(completedAssignment.getAssignmentDate());
        LocalDate nextStartDate = latestDate.plusDays(1).isBefore(today) ? today : latestDate.plusDays(1);
        LocalDate nextEndDate = nextStartDate.plusDays(activeMembers.size() - 1L);

        generateForRangeInternal(
                nextStartDate,
                nextEndDate,
                true,
                triggeringUser,
                activeMembers,
                "Auto-assigned next cleaning rotation cycle after all members completed tasks");
    }
}
