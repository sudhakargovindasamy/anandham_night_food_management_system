package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.CleaningAssignmentDto;
import com.anandham.foodmonitor.dto.CookingAssignmentDto;
import com.anandham.foodmonitor.dto.DashboardSummaryDto;
import com.anandham.foodmonitor.dto.FoodRecordDto;
import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.CleaningAssignment;
import com.anandham.foodmonitor.entity.CookingAssignment;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.repository.CleaningAssignmentRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentMemberRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentRepository;
import com.anandham.foodmonitor.repository.MemberRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final MemberRepository memberRepository;
    private final CookingAssignmentRepository cookingAssignmentRepository;
    private final CookingAssignmentMemberRepository cookingMemberRepository;
    private final CleaningAssignmentRepository cleaningAssignmentRepository;
    private final FoodService foodService;
    private final DtoMapper dtoMapper;

    public DashboardService(
            MemberRepository memberRepository,
            CookingAssignmentRepository cookingAssignmentRepository,
            CookingAssignmentMemberRepository cookingMemberRepository,
            CleaningAssignmentRepository cleaningAssignmentRepository,
            FoodService foodService,
            DtoMapper dtoMapper) {
        this.memberRepository = memberRepository;
        this.cookingAssignmentRepository = cookingAssignmentRepository;
        this.cookingMemberRepository = cookingMemberRepository;
        this.cleaningAssignmentRepository = cleaningAssignmentRepository;
        this.foodService = foodService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryDto getSummary() {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        LocalDate weekAhead = today.plusDays(7);

        long activeMembers = memberRepository.countByStatus(MemberStatus.ACTIVE);

        CookingAssignment todayCookEntity = cookingAssignmentRepository.findByAssignmentDate(today).orElse(null);
        CleaningAssignment todayCleanEntity = cleaningAssignmentRepository.findByAssignmentDate(today).orElse(null);
        long todayPending = countWithStatus(todayCookEntity, todayCleanEntity, AssignmentStatus.PENDING);
        long todayCompleted = countWithStatus(todayCookEntity, todayCleanEntity, AssignmentStatus.COMPLETED);
        long todayTotal = todayPending + todayCompleted;

        CookingAssignment tomorrowCookEntity = cookingAssignmentRepository.findByAssignmentDate(tomorrow).orElse(null);
        CleaningAssignment tomorrowCleanEntity = cleaningAssignmentRepository.findByAssignmentDate(tomorrow).orElse(null);
        long tomorrowPending = countWithStatus(tomorrowCookEntity, tomorrowCleanEntity, AssignmentStatus.PENDING);
        long tomorrowCompleted = countWithStatus(tomorrowCookEntity, tomorrowCleanEntity, AssignmentStatus.COMPLETED);
        long tomorrowTotal = tomorrowPending + tomorrowCompleted;

        boolean showingTomorrow = (todayTotal > 0 && todayPending == 0 && tomorrowTotal > 0)
                || (todayTotal == 0 && tomorrowTotal > 0);
        LocalDate activeDutyDate = showingTomorrow ? tomorrow : today;

        long dailyPending = showingTomorrow ? tomorrowPending : todayPending;
        long dailyCompleted = showingTomorrow ? tomorrowCompleted : todayCompleted;

        CookingAssignmentDto todayCooking = todayCookEntity != null ? dtoMapper.toCookingDto(todayCookEntity) : null;
        CleaningAssignmentDto todayCleaning = todayCleanEntity != null
                ? CleaningRotationService.toCleaningDtosWithReplacementInfo(
                        cleaningAssignmentRepository, dtoMapper, List.of(todayCleanEntity)).get(0)
                : null;
        FoodRecordDto todayFood = foodService.getByDate(today);

        CookingAssignmentDto activeCooking = showingTomorrow
                ? (tomorrowCookEntity != null ? dtoMapper.toCookingDto(tomorrowCookEntity) : null)
                : todayCooking;
        CleaningAssignmentDto activeCleaning = showingTomorrow
                ? (tomorrowCleanEntity != null
                        ? CleaningRotationService.toCleaningDtosWithReplacementInfo(
                                cleaningAssignmentRepository, dtoMapper, List.of(tomorrowCleanEntity)).get(0)
                        : null)
                : todayCleaning;
        FoodRecordDto activeFood = showingTomorrow ? foodService.getByDate(tomorrow) : todayFood;

        LocalDate upcomingStart = activeDutyDate.plusDays(1);
        List<CookingAssignmentDto> upcomingCooking = upcomingStart.isAfter(weekAhead)
                ? List.of()
                : cookingAssignmentRepository
                        .findByAssignmentDateBetweenOrderByAssignmentDateAsc(upcomingStart, weekAhead)
                        .stream()
                        .map(dtoMapper::toCookingDto)
                        .toList();

        List<CleaningAssignmentDto> upcomingCleaning = upcomingStart.isAfter(weekAhead)
                ? List.of()
                : CleaningRotationService.toCleaningDtosWithReplacementInfo(
                        cleaningAssignmentRepository,
                        dtoMapper,
                        cleaningAssignmentRepository
                                .findByAssignmentDateBetweenAndStatusNotOrderByAssignmentDateAsc(
                                        upcomingStart, weekAhead, AssignmentStatus.REMOVED));

        List<DashboardSummaryDto.MemberWorkloadDto> workload = memberRepository.findAllByOrderByStatusAscFullNameAsc()
                .stream()
                .map(this::buildMemberWorkload)
                .toList();

        return new DashboardSummaryDto(
                today,
                activeDutyDate,
                showingTomorrow,
                activeMembers,
                dailyPending,
                dailyCompleted,
                todayPending,
                todayCompleted,
                todayCooking,
                todayCleaning,
                todayFood,
                activeCooking,
                activeCleaning,
                activeFood,
                upcomingCooking,
                upcomingCleaning,
                workload);
    }

    private long countWithStatus(
            CookingAssignment cooking,
            CleaningAssignment cleaning,
            AssignmentStatus targetStatus) {
        long count = 0;
        if (cooking != null && cooking.getStatus() == targetStatus) {
            count++;
        }
        if (cleaning != null && cleaning.getStatus() == targetStatus) {
            count++;
        }
        return count;
    }

    private DashboardSummaryDto.MemberWorkloadDto buildMemberWorkload(Member member) {
        long cookingTotal = cookingMemberRepository.countByMemberId(member.getId());
        long cookingDone = cookingMemberRepository.countByMemberIdAndStatus(member.getId(), AssignmentStatus.COMPLETED);
        long cleaningTotal = cleaningAssignmentRepository.countByMemberId(member.getId());
        long cleaningDone = cleaningAssignmentRepository.countByMemberIdAndStatus(member.getId(), AssignmentStatus.COMPLETED);

        long total = cookingTotal + cleaningTotal;
        long completed = cookingDone + cleaningDone;
        long pending = total - completed;

        return new DashboardSummaryDto.MemberWorkloadDto(
                member.getId(),
                member.getMemberCode(),
                member.getFullName(),
                member.getStatus().name(),
                cookingTotal,
                cleaningTotal,
                total,
                completed,
                pending);
    }
}
