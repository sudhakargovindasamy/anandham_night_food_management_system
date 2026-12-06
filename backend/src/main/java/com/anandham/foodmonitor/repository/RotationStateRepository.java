package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.RotationState;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RotationStateRepository extends JpaRepository<RotationState, AssignmentType> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RotationState r WHERE r.assignmentType = :type")
    Optional<RotationState> findByAssignmentTypeForUpdate(@Param("type") AssignmentType type);
}
