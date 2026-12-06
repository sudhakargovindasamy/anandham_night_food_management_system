package com.anandham.foodmonitor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "rotation_state")
public class RotationState {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "assignment_type", nullable = false, length = 20)
    private AssignmentType assignmentType;

    @Column(name = "current_cycle", nullable = false)
    private long currentCycle = 1L;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public RotationState() {
    }

    public RotationState(AssignmentType assignmentType, long currentCycle) {
        this.assignmentType = assignmentType;
        this.currentCycle = currentCycle;
    }

    @PrePersist
    @PreUpdate
    void onSave() {
        this.updatedAt = Instant.now();
    }

    public AssignmentType getAssignmentType() {
        return assignmentType;
    }

    public void setAssignmentType(AssignmentType assignmentType) {
        this.assignmentType = assignmentType;
    }

    public long getCurrentCycle() {
        return currentCycle;
    }

    public void setCurrentCycle(long currentCycle) {
        this.currentCycle = currentCycle;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
