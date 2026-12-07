package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.CleaningAssignment;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CleaningAssignmentRepository extends JpaRepository<CleaningAssignment, Long> {

    interface MemberCleaningStats {
        Long getMemberId();
        Long getTotalCount();
        LocalDate getLastDate();
    }

    interface MemberCleaningWorkloadCounts {
        Long getMemberId();
        Long getTotalCount();
        Long getCompletedCount();
    }

    @Query("""
            SELECT ca.member.id AS memberId,
                   COUNT(ca.id) AS totalCount,
                   SUM(CASE WHEN ca.status = com.anandham.foodmonitor.entity.AssignmentStatus.COMPLETED THEN 1L ELSE 0L END) AS completedCount
            FROM CleaningAssignment ca
            WHERE ca.status <> com.anandham.foodmonitor.entity.AssignmentStatus.REMOVED
            GROUP BY ca.member.id
            """)
    List<MemberCleaningWorkloadCounts> aggregateWorkloadCounts();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ca FROM CleaningAssignment ca WHERE ca.id = :id")
    Optional<CleaningAssignment> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT ca FROM CleaningAssignment ca
            WHERE ca.assignmentDate = :assignmentDate
              AND ca.status <> com.anandham.foodmonitor.entity.AssignmentStatus.REMOVED
            """)
    Optional<CleaningAssignment> findByAssignmentDate(@Param("assignmentDate") LocalDate assignmentDate);

    List<CleaningAssignment> findAllByOrderByAssignmentDateAsc();

    List<CleaningAssignment> findByStatusNotOrderByAssignmentDateAsc(AssignmentStatus excludedStatus);

    List<CleaningAssignment> findByAssignmentDateBetweenOrderByAssignmentDateAsc(LocalDate startDate, LocalDate endDate);

    List<CleaningAssignment> findByAssignmentDateBetweenAndStatusNotOrderByAssignmentDateAsc(
            LocalDate startDate, LocalDate endDate, AssignmentStatus excludedStatus);

    List<CleaningAssignment> findByAssignmentDateGreaterThanEqualAndStatusOrderByAssignmentDateAsc(
            LocalDate startDate, AssignmentStatus status);

    long countByAssignmentDateGreaterThanEqualAndStatus(LocalDate startDate, AssignmentStatus status);

    long countByAssignmentDateLessThanAndStatus(LocalDate beforeDate, AssignmentStatus status);

    List<CleaningAssignment> findByMemberIdAndStatusNotOrderByAssignmentDateDesc(
            Long memberId, AssignmentStatus excludedStatus);

    boolean existsByMemberIdAndRotationCycleAndStatusNot(
            Long memberId, Long rotationCycle, AssignmentStatus excludedStatus);

    @Query("""
            SELECT ca.member.id AS memberId,
                   COUNT(ca.id) AS totalCount,
                   MAX(ca.assignmentDate) AS lastDate
            FROM CleaningAssignment ca
            WHERE ca.status <> com.anandham.foodmonitor.entity.AssignmentStatus.REMOVED
            GROUP BY ca.member.id
            """)
    List<MemberCleaningStats> aggregateStatsByMember();

    @Query("""
            SELECT COUNT(ca.id) FROM CleaningAssignment ca
            WHERE ca.member.id = :memberId
              AND ca.status <> com.anandham.foodmonitor.entity.AssignmentStatus.REMOVED
            """)
    long countByMemberId(@Param("memberId") Long memberId);

    long countByMemberIdAndStatus(Long memberId, AssignmentStatus status);

    long countByStatus(AssignmentStatus status);

    long countByStatusNot(AssignmentStatus excludedStatus);

    boolean existsByMemberIdAndStatus(Long memberId, AssignmentStatus status);

    @Query("""
            SELECT MAX(ca.assignmentDate) FROM CleaningAssignment ca
            WHERE ca.status <> com.anandham.foodmonitor.entity.AssignmentStatus.REMOVED
            """)
    Optional<LocalDate> findMaxActiveAssignmentDate();

    Optional<CleaningAssignment> findFirstByAssignmentDateLessThanAndStatusOrderByAssignmentDateAsc(
            LocalDate assignmentDate, AssignmentStatus status);

    List<CleaningAssignment> findByAssignmentDateInAndStatusOrderByRemovedAtDescIdDesc(
            Collection<LocalDate> assignmentDates, AssignmentStatus status);

    Optional<CleaningAssignment> findFirstByMemberIdAndStatusAndAssignmentDateGreaterThanOrderByAssignmentDateAsc(
            Long memberId, AssignmentStatus status, LocalDate afterDate);

    Optional<CleaningAssignment> findFirstByMemberIdAndStatusAndIdNotOrderByAssignmentDateAsc(
            Long memberId, AssignmentStatus status, Long excludedId);
}
