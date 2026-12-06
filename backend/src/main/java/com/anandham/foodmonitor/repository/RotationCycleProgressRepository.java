package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.RotationCycleProgress;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RotationCycleProgressRepository extends JpaRepository<RotationCycleProgress, Long> {

    boolean existsByAssignmentType(AssignmentType assignmentType);

    @Query("""
            SELECT r.member.id FROM RotationCycleProgress r
            WHERE r.assignmentType = :type AND r.cycleNumber = :cycleNumber
            """)
    List<Long> findServedMemberIds(
            @Param("type") AssignmentType type,
            @Param("cycleNumber") long cycleNumber);

    boolean existsByAssignmentTypeAndCycleNumberAndMemberId(
            AssignmentType assignmentType,
            long cycleNumber,
            Long memberId);

    void deleteByAssignmentTypeAndCycleNumberAndMemberId(
            AssignmentType assignmentType,
            long cycleNumber,
            Long memberId);

    long countByAssignmentTypeAndMemberId(AssignmentType assignmentType, Long memberId);

    @Query("""
            SELECT MAX(r.cycleNumber) FROM RotationCycleProgress r
            WHERE r.assignmentType = :type AND r.member.id = :memberId
            """)
    Optional<Long> findMaxCycleNumber(
            @Param("type") AssignmentType type,
            @Param("memberId") Long memberId);
}
