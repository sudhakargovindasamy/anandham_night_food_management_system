package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.AssignmentHistoryDto;
import com.anandham.foodmonitor.entity.AssignmentHistory;
import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.repository.AssignmentHistoryRepository;
import com.anandham.foodmonitor.security.CurrentUserService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HistoryService {

    private final AssignmentHistoryRepository assignmentHistoryRepository;
    private final CurrentUserService currentUserService;
    private final DtoMapper dtoMapper;

    public HistoryService(
            AssignmentHistoryRepository assignmentHistoryRepository,
            CurrentUserService currentUserService,
            DtoMapper dtoMapper) {
        this.assignmentHistoryRepository = assignmentHistoryRepository;
        this.currentUserService = currentUserService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional
    public void record(
            AssignmentType type,
            LocalDate assignmentDate,
            Member member,
            String action,
            User performedBy,
            String details) {
        AssignmentHistory entry = new AssignmentHistory();
        entry.setAssignmentType(type);
        entry.setAssignmentDate(assignmentDate);
        entry.setMember(member);
        entry.setAction(action);
        entry.setPerformedByUser(performedBy);
        entry.setDetails(details);
        assignmentHistoryRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<AssignmentHistoryDto> searchHistory(
            LocalDate fromDate,
            LocalDate toDate,
            Long requestedMemberId,
            AssignmentType type) {
        User current = currentUserService.requireCurrentUser();
        Long effectiveMemberId = requestedMemberId;
        if (!currentUserService.isAdmin(current)) {
            if (current.getMember() == null) {
                return List.of();
            }
            effectiveMemberId = current.getMember().getId();
        }

        return assignmentHistoryRepository.search(fromDate, toDate, effectiveMemberId, type)
                .stream()
                .map(dtoMapper::toHistoryDto)
                .toList();
    }
}
