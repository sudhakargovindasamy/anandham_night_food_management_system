package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.CookingAssignment;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CookingAssignmentRepository extends JpaRepository<CookingAssignment, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ca FROM CookingAssignment ca WHERE ca.id = :id")
    Optional<CookingAssignment> findByIdForUpdate(@Param("id") Long id);

    Optional<CookingAssignment> findByAssignmentDate(LocalDate assignmentDate);

    List<CookingAssignment> findAllByOrderByAssignmentDateAsc();

    List<CookingAssignment> findByAssignmentDateBetweenOrderByAssignmentDateAsc(LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT DISTINCT ca FROM CookingAssignment ca
            JOIN ca.members m
            WHERE m.member.id = :memberId
            ORDER BY ca.assignmentDate DESC
            """)
    List<CookingAssignment> findByMemberIdOrderByDateDesc(@Param("memberId") Long memberId);

    Optional<CookingAssignment> findTopByAssignmentDateLessThanOrderByAssignmentDateDesc(LocalDate date);

    @Query("SELECT MAX(ca.assignmentDate) FROM CookingAssignment ca")
    Optional<LocalDate> findMaxAssignmentDate();

    long countByStatus(AssignmentStatus status);
}
