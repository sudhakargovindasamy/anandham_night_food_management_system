package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.CleaningAssignment;
import com.anandham.foodmonitor.entity.CookingAssignment;
import com.anandham.foodmonitor.entity.CookingAssignmentMember;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.RotationCycleProgress;
import com.anandham.foodmonitor.entity.RotationState;
import com.anandham.foodmonitor.repository.CleaningAssignmentRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentRepository;
import com.anandham.foodmonitor.repository.RotationCycleProgressRepository;
import com.anandham.foodmonitor.repository.RotationStateRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class RotationCycleService {

    private final RotationStateRepository rotationStateRepository;
    private final RotationCycleProgressRepository progressRepository;
    private final CookingAssignmentRepository cookingAssignmentRepository;
    private final CleaningAssignmentRepository cleaningAssignmentRepository;

    public RotationCycleService(
            RotationStateRepository rotationStateRepository,
            RotationCycleProgressRepository progressRepository,
            CookingAssignmentRepository cookingAssignmentRepository,
            CleaningAssignmentRepository cleaningAssignmentRepository) {
        this.rotationStateRepository = rotationStateRepository;
        this.progressRepository = progressRepository;
        this.cookingAssignmentRepository = cookingAssignmentRepository;
        this.cleaningAssignmentRepository = cleaningAssignmentRepository;
    }

    public record PickedMember(Member member, long cycleNumber) {
    }

    public static final class CycleTracker {
        private final AssignmentType type;
        private final RotationState state;
        private Set<Long> servedInCurrentCycle;
        private Set<Long> servedInNextCycle;

        private CycleTracker(
                AssignmentType type,
                RotationState state,
                Set<Long> servedInCurrentCycle,
                Set<Long> servedInNextCycle) {
            this.type = type;
            this.state = state;
            this.servedInCurrentCycle = servedInCurrentCycle;
            this.servedInNextCycle = servedInNextCycle;
        }
    }

    public CycleTracker loadTracker(AssignmentType type, List<Member> activeMembers) {
        RotationState state = rotationStateRepository.findById(type)
                .orElseGet(() -> rotationStateRepository.save(new RotationState(type, 1L)));

        if (!progressRepository.existsByAssignmentType(type)) {
            backfillExistingAssignments(type, state, activeMembers);
        }

        Set<Long> currentServed = new HashSet<>(
                progressRepository.findServedMemberIds(type, state.getCurrentCycle()));
        Set<Long> nextServed = new HashSet<>(
                progressRepository.findServedMemberIds(type, state.getCurrentCycle() + 1));

        CycleTracker tracker = new CycleTracker(type, state, currentServed, nextServed);
        advanceCycleIfComplete(tracker, activeMembers);
        return tracker;
    }

    public Member pickNextMember(
            CycleTracker tracker,
            List<Member> activeMembers,
            List<Member> eligibleOnDate,
            Set<Long> excludedMemberIds) {
        return pickNextAssignment(tracker, activeMembers, eligibleOnDate, excludedMemberIds).member();
    }

    public PickedMember pickNextAssignment(
            CycleTracker tracker,
            List<Member> activeMembers,
            List<Member> eligibleOnDate,
            Set<Long> excludedMemberIds) {
        advanceCycleIfComplete(tracker, activeMembers);

        Member chosen = findFirstUnserved(eligibleOnDate, excludedMemberIds, tracker.servedInCurrentCycle);
        if (chosen != null) {
            long assignedCycle = tracker.state.getCurrentCycle();
            recordServed(tracker.type, assignedCycle, chosen, tracker.servedInCurrentCycle);
            advanceCycleIfComplete(tracker, activeMembers);
            return new PickedMember(chosen, assignedCycle);
        }

        // All eligible candidates on this date have already served in currentCycle.
        // Because advanceCycleIfComplete ran above, at least one active member is currently excluded on this date
        // (e.g. assigned to the other responsibility today). Defer that excluded member's turn in currentCycle
        // and count the chosen replacement toward currentCycle + 1 so fairness stays intact.
        long nextCycle = tracker.state.getCurrentCycle() + 1;
        Member deferredPick = findFirstUnserved(eligibleOnDate, excludedMemberIds, tracker.servedInNextCycle);
        if (deferredPick == null) {
            deferredPick = eligibleOnDate.stream()
                    .filter(m -> !excludedMemberIds.contains(m.getId()))
                    .findFirst()
                    .orElseThrow();
        }
        recordServed(tracker.type, nextCycle, deferredPick, tracker.servedInNextCycle);
        return new PickedMember(deferredPick, nextCycle);
    }

    public long recordCleaningReplacement(List<Member> activeMembers, Member replacement) {
        CycleTracker tracker = loadTracker(AssignmentType.CLEANING, activeMembers);
        long cycle = tracker.state.getCurrentCycle();
        if (!tracker.servedInCurrentCycle.contains(replacement.getId())) {
            recordServed(AssignmentType.CLEANING, cycle, replacement, tracker.servedInCurrentCycle);
            advanceCycleIfComplete(tracker, activeMembers);
        }
        return cycle;
    }

    public void recordCookingAssignments(List<Member> activeMembers, List<Member> assignedCooks) {
        if (assignedCooks == null || assignedCooks.isEmpty()) {
            return;
        }
        CycleTracker tracker = loadTracker(AssignmentType.COOKING, activeMembers);
        for (Member cook : assignedCooks) {
            if (cook == null) {
                continue;
            }
            advanceCycleIfComplete(tracker, activeMembers);
            long cycle = tracker.state.getCurrentCycle();
            recordServed(AssignmentType.COOKING, cycle, cook, tracker.servedInCurrentCycle);
            advanceCycleIfComplete(tracker, activeMembers);
        }
    }

    public long recordNewActiveMemberTurn(List<Member> activeMembers, Member newMember) {
        RotationState state = rotationStateRepository.findById(AssignmentType.CLEANING)
                .orElseGet(() -> rotationStateRepository.save(new RotationState(AssignmentType.CLEANING, 1L)));

        long currentCycle = state.getCurrentCycle();
        List<Long> servedInCurrent = progressRepository.findServedMemberIds(AssignmentType.CLEANING, currentCycle);

        if (servedInCurrent.isEmpty() && currentCycle > 1
                && !progressRepository.existsByAssignmentTypeAndCycleNumberAndMemberId(
                        AssignmentType.CLEANING, currentCycle - 1, newMember.getId())) {
            long closingCycle = currentCycle - 1;
            Set<Long> servedPrev = new HashSet<>(
                    progressRepository.findServedMemberIds(AssignmentType.CLEANING, closingCycle));
            recordServed(AssignmentType.CLEANING, closingCycle, newMember, servedPrev);
            return closingCycle;
        }

        return recordCleaningReplacement(activeMembers, newMember);
    }

    public void releaseCleaningCycleSlot(Member member, Long rotationCycle) {
        if (member == null) {
            return;
        }

        RotationState state = rotationStateRepository.findById(AssignmentType.CLEANING).orElse(null);

        if (rotationCycle != null) {
            boolean stillHasActiveAssignmentInCycle = cleaningAssignmentRepository
                    .existsByMemberIdAndRotationCycleAndStatusNot(
                            member.getId(), rotationCycle, AssignmentStatus.REMOVED);
            if (!stillHasActiveAssignmentInCycle) {
                progressRepository.deleteByAssignmentTypeAndCycleNumberAndMemberId(
                        AssignmentType.CLEANING, rotationCycle, member.getId());
                if (state != null && rotationCycle < state.getCurrentCycle()) {
                    state.setCurrentCycle(rotationCycle);
                    rotationStateRepository.save(state);
                }
            }
            return;
        }

        // Fallback for legacy cleaning rows created prior to rotation_cycle tracking
        long activeCount = cleaningAssignmentRepository.countByMemberId(member.getId());
        long progressCount = progressRepository.countByAssignmentTypeAndMemberId(
                AssignmentType.CLEANING, member.getId());
        if (progressCount > activeCount) {
            progressRepository.findMaxCycleNumber(AssignmentType.CLEANING, member.getId())
                    .ifPresent(maxCycle -> {
                        progressRepository.deleteByAssignmentTypeAndCycleNumberAndMemberId(
                                AssignmentType.CLEANING, maxCycle, member.getId());
                        if (state != null && maxCycle < state.getCurrentCycle()) {
                            state.setCurrentCycle(maxCycle);
                            rotationStateRepository.save(state);
                        }
                    });
        }
    }

    private Member findFirstUnserved(
            List<Member> candidates,
            Set<Long> excludedMemberIds,
            Set<Long> servedMemberIds) {
        for (Member candidate : candidates) {
            if (!excludedMemberIds.contains(candidate.getId())
                    && !servedMemberIds.contains(candidate.getId())) {
                return candidate;
            }
        }
        return null;
    }

    private void advanceCycleIfComplete(CycleTracker tracker, List<Member> activeMembers) {
        if (activeMembers.isEmpty()) {
            return;
        }
        Set<Long> activeIds = activeMembers.stream().map(Member::getId).collect(Collectors.toSet());
        while (tracker.servedInCurrentCycle.containsAll(activeIds)) {
            long nextCycle = tracker.state.getCurrentCycle() + 1;
            tracker.state.setCurrentCycle(nextCycle);
            rotationStateRepository.save(tracker.state);

            tracker.servedInCurrentCycle = tracker.servedInNextCycle;
            tracker.servedInNextCycle = new HashSet<>(
                    progressRepository.findServedMemberIds(tracker.type, nextCycle + 1));
        }
    }

    private void recordServed(
            AssignmentType type,
            long cycleNumber,
            Member member,
            Set<Long> targetSet) {
        if (targetSet.contains(member.getId())) {
            return;
        }
        if (!progressRepository.existsByAssignmentTypeAndCycleNumberAndMemberId(type, cycleNumber, member.getId())) {
            RotationCycleProgress entry = new RotationCycleProgress();
            entry.setAssignmentType(type);
            entry.setCycleNumber(cycleNumber);
            entry.setMember(member);
            progressRepository.save(entry);
        }
        targetSet.add(member.getId());
    }

    private void backfillExistingAssignments(
            AssignmentType type,
            RotationState state,
            List<Member> activeMembers) {
        Set<Long> activeIds = activeMembers.stream().map(Member::getId).collect(Collectors.toSet());
        long cycle = state.getCurrentCycle();
        Set<Long> seenInCycle = new HashSet<>();

        if (type == AssignmentType.COOKING) {
            List<CookingAssignment> existing = cookingAssignmentRepository.findAllByOrderByAssignmentDateAsc();
            for (CookingAssignment assignment : existing) {
                for (CookingAssignmentMember slot : assignment.getMembers()) {
                    Member member = slot.getMember();
                    recordServed(type, cycle, member, seenInCycle);
                    if (!activeIds.isEmpty() && seenInCycle.containsAll(activeIds)) {
                        cycle++;
                        seenInCycle.clear();
                    }
                }
            }
        } else {
            List<CleaningAssignment> existing = cleaningAssignmentRepository
                    .findByStatusNotOrderByAssignmentDateAsc(AssignmentStatus.REMOVED);
            for (CleaningAssignment assignment : existing) {
                Member member = assignment.getMember();
                assignment.setRotationCycle(cycle);
                cleaningAssignmentRepository.save(assignment);
                recordServed(type, cycle, member, seenInCycle);
                if (!activeIds.isEmpty() && seenInCycle.containsAll(activeIds)) {
                    cycle++;
                    seenInCycle.clear();
                }
            }
        }

        if (cycle != state.getCurrentCycle()) {
            state.setCurrentCycle(cycle);
            rotationStateRepository.save(state);
        }
    }
}
