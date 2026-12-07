package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.CleaningAssignmentDto;
import com.anandham.foodmonitor.dto.CookingAssignmentDto;
import com.anandham.foodmonitor.dto.DashboardSummaryDto;
import com.anandham.foodmonitor.dto.FoodRecordDto;
import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.CleaningAssignment;
import com.anandham.foodmonitor.entity.CookingAssignment;
import com.anandham.foodmonitor.entity.FoodRecord;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.repository.CleaningAssignmentRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentMemberRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentRepository;
import com.anandham.foodmonitor.repository.FoodRecordRepository;
import com.anandham.foodmonitor.repository.MemberRepository;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final MemberRepository memberRepository;
    private final CookingAssignmentRepository cookingAssignmentRepository;
    private final CookingAssignmentMemberRepository cookingMemberRepository;
    private final CleaningAssignmentRepository cleaningAssignmentRepository;
    private final FoodRecordRepository foodRecordRepository;
    private final FoodService foodService;
    private final DtoMapper dtoMapper;

    public DashboardService(
            MemberRepository memberRepository,
            CookingAssignmentRepository cookingAssignmentRepository,
            CookingAssignmentMemberRepository cookingMemberRepository,
            CleaningAssignmentRepository cleaningAssignmentRepository,
            FoodRecordRepository foodRecordRepository,
            FoodService foodService,
            DtoMapper dtoMapper) {
        this.memberRepository = memberRepository;
        this.cookingAssignmentRepository = cookingAssignmentRepository;
        this.cookingMemberRepository = cookingMemberRepository;
        this.cleaningAssignmentRepository = cleaningAssignmentRepository;
        this.foodRecordRepository = foodRecordRepository;
        this.foodService = foodService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryDto getSummary() {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        LocalDate weekAhead = today.plusDays(7);

        // Batch fetch 8-day window of cooking and cleaning in 2 queries instead of separate per-day queries
        List<CookingAssignment> windowCooking = cookingAssignmentRepository
                .findByAssignmentDateBetweenOrderByAssignmentDateAsc(today, weekAhead);
        Map<LocalDate, CookingAssignment> cookingByDate = windowCooking.stream()
                .collect(Collectors.toMap(CookingAssignment::getAssignmentDate, Function.identity(), (a, b) -> a));

        List<CleaningAssignment> windowCleaning = cleaningAssignmentRepository
                .findByAssignmentDateBetweenAndStatusNotOrderByAssignmentDateAsc(
                        today, weekAhead, AssignmentStatus.REMOVED);
        List<CleaningAssignmentDto> windowCleaningDtos = CleaningRotationService
                .toCleaningDtosWithReplacementInfo(cleaningAssignmentRepository, dtoMapper, windowCleaning);
        Map<LocalDate, CleaningAssignment> cleaningByDate = windowCleaning.stream()
                .collect(Collectors.toMap(CleaningAssignment::getAssignmentDate, Function.identity(), (a, b) -> a));
        Map<LocalDate, CleaningAssignmentDto> cleaningDtoByDate = windowCleaningDtos.stream()
                .collect(Collectors.toMap(CleaningAssignmentDto::assignmentDate, Function.identity(), (a, b) -> a));

        CookingAssignment todayCookEntity = cookingByDate.get(today);
        CleaningAssignment todayCleanEntity = cleaningByDate.get(today);
        long todayPending = countWithStatus(todayCookEntity, todayCleanEntity, AssignmentStatus.PENDING);
        long todayCompleted = countWithStatus(todayCookEntity, todayCleanEntity, AssignmentStatus.COMPLETED);
        long todayTotal = todayPending + todayCompleted;

        CookingAssignment tomorrowCookEntity = cookingByDate.get(tomorrow);
        CleaningAssignment tomorrowCleanEntity = cleaningByDate.get(tomorrow);
        long tomorrowPending = countWithStatus(tomorrowCookEntity, tomorrowCleanEntity, AssignmentStatus.PENDING);
        long tomorrowCompleted = countWithStatus(tomorrowCookEntity, tomorrowCleanEntity, AssignmentStatus.COMPLETED);
        long tomorrowTotal = tomorrowPending + tomorrowCompleted;

        boolean showingTomorrow = (todayTotal > 0 && todayPending == 0 && tomorrowTotal > 0)
                || (todayTotal == 0 && tomorrowTotal > 0);
        LocalDate activeDutyDate = showingTomorrow ? tomorrow : today;

        long dailyPending = showingTomorrow ? tomorrowPending : todayPending;
        long dailyCompleted = showingTomorrow ? tomorrowCompleted : todayCompleted;

        CookingAssignmentDto todayCooking = todayCookEntity != null ? dtoMapper.toCookingDto(todayCookEntity) : null;
        CleaningAssignmentDto todayCleaning = cleaningDtoByDate.get(today);

        Map<LocalDate, FoodRecord> foodByDate = foodRecordRepository
                .findByAssignmentDateBetweenOrderByAssignmentDateDesc(today, tomorrow)
                .stream()
                .collect(Collectors.toMap(FoodRecord::getAssignmentDate, Function.identity(), (a, b) -> a));
        FoodRecordDto todayFood = foodService.buildRecordDtoForDate(today, foodByDate.get(today), todayCookEntity);
        FoodRecordDto tomorrowFood = foodService.buildRecordDtoForDate(tomorrow, foodByDate.get(tomorrow), tomorrowCookEntity);

        CookingAssignmentDto activeCooking = showingTomorrow
                ? (tomorrowCookEntity != null ? dtoMapper.toCookingDto(tomorrowCookEntity) : null)
                : todayCooking;
        CleaningAssignmentDto activeCleaning = showingTomorrow ? cleaningDtoByDate.get(tomorrow) : todayCleaning;
        FoodRecordDto activeFood = showingTomorrow ? tomorrowFood : todayFood;

        List<CookingAssignmentDto> upcomingCooking = windowCooking.stream()
                .filter(ca -> ca.getAssignmentDate().isAfter(activeDutyDate))
                .map(dtoMapper::toCookingDto)
                .toList();

        List<CleaningAssignmentDto> upcomingCleaning = windowCleaningDtos.stream()
                .filter(dto -> dto.assignmentDate().isAfter(activeDutyDate))
                .toList();

        // Batch workload aggregation in 2 GROUP BY queries instead of 4 queries per member
        List<Member> allMembers = memberRepository.findAllByOrderByStatusAscFullNameAsc();
        long activeMembers = allMembers.stream().filter(m -> m.getStatus() == MemberStatus.ACTIVE).count();

        Map<Long, CookingAssignmentMemberRepository.MemberWorkloadCounts> cookingStats = new HashMap<>();
        for (CookingAssignmentMemberRepository.MemberWorkloadCounts row : cookingMemberRepository.aggregateWorkloadCounts()) {
            cookingStats.put(row.getMemberId(), row);
        }
        Map<Long, CleaningAssignmentRepository.MemberCleaningWorkloadCounts> cleaningStats = new HashMap<>();
        for (CleaningAssignmentRepository.MemberCleaningWorkloadCounts row : cleaningAssignmentRepository.aggregateWorkloadCounts()) {
            cleaningStats.put(row.getMemberId(), row);
        }

        List<DashboardSummaryDto.MemberWorkloadDto> workload = allMembers.stream()
                .map(member -> buildMemberWorkload(
                        member,
                        cookingStats.get(member.getId()),
                        cleaningStats.get(member.getId())))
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

    private DashboardSummaryDto.MemberWorkloadDto buildMemberWorkload(
            Member member,
            CookingAssignmentMemberRepository.MemberWorkloadCounts cookingRow,
            CleaningAssignmentRepository.MemberCleaningWorkloadCounts cleaningRow) {
        long cookingTotal = cookingRow != null && cookingRow.getTotalCount() != null ? cookingRow.getTotalCount() : 0L;
        long cookingDone = cookingRow != null && cookingRow.getCompletedCount() != null ? cookingRow.getCompletedCount() : 0L;
        long cleaningTotal = cleaningRow != null && cleaningRow.getTotalCount() != null ? cleaningRow.getTotalCount() : 0L;
        long cleaningDone = cleaningRow != null && cleaningRow.getCompletedCount() != null ? cleaningRow.getCompletedCount() : 0L;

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
