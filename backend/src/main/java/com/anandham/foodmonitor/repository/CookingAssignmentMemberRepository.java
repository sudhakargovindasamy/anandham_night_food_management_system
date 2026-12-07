package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.CookingAssignmentMember;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CookingAssignmentMemberRepository extends JpaRepository<CookingAssignmentMember, Long> {

    interface MemberAssignmentStats {
        Long getMemberId();
        Long getTotalCount();
        LocalDate getLastDate();
    }

    interface MemberWorkloadCounts {
        Long getMemberId();
        Long getTotalCount();
        Long getCompletedCount();
    }

    @Query("""
            SELECT cam.member.id AS memberId,
                   COUNT(cam.id) AS totalCount,
                   SUM(CASE WHEN cam.cookingAssignment.status = com.anandham.foodmonitor.entity.AssignmentStatus.COMPLETED THEN 1L ELSE 0L END) AS completedCount
            FROM CookingAssignmentMember cam
            GROUP BY cam.member.id
            """)
    List<MemberWorkloadCounts> aggregateWorkloadCounts();

    @Query("""
            SELECT cam.member.id AS memberId,
                   COUNT(cam.id) AS totalCount,
                   MAX(cam.cookingAssignment.assignmentDate) AS lastDate
            FROM CookingAssignmentMember cam
            GROUP BY cam.member.id
            """)
    List<MemberAssignmentStats> aggregateStatsByMember();

    long countByMemberId(Long memberId);

    @Query("""
            SELECT COUNT(cam.id) FROM CookingAssignmentMember cam
            WHERE cam.member.id = :memberId AND cam.cookingAssignment.status = :status
            """)
    long countByMemberIdAndStatus(@Param("memberId") Long memberId, @Param("status") AssignmentStatus status);
}
