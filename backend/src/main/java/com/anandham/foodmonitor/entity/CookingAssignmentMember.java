package com.anandham.foodmonitor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "cooking_assignment_members",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_cooking_assignment_member", columnNames = {"cooking_assignment_id", "member_id"}),
        @UniqueConstraint(name = "uq_cooking_assignment_slot", columnNames = {"cooking_assignment_id", "slot_order"})
    }
)
public class CookingAssignmentMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cooking_assignment_id", nullable = false)
    private CookingAssignment cookingAssignment;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "slot_order", nullable = false)
    private Short slotOrder;

    public Long getId() {
        return id;
    }

    public CookingAssignment getCookingAssignment() {
        return cookingAssignment;
    }

    public void setCookingAssignment(CookingAssignment cookingAssignment) {
        this.cookingAssignment = cookingAssignment;
    }

    public Member getMember() {
        return member;
    }

    public void setMember(Member member) {
        this.member = member;
    }

    public Short getSlotOrder() {
        return slotOrder;
    }

    public void setSlotOrder(Short slotOrder) {
        this.slotOrder = slotOrder;
    }
}
