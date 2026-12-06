package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.FoodRecord;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodRecordRepository extends JpaRepository<FoodRecord, Long> {
    Optional<FoodRecord> findByAssignmentDate(LocalDate assignmentDate);
    List<FoodRecord> findByAssignmentDateBetweenOrderByAssignmentDateDesc(LocalDate fromDate, LocalDate toDate);
}
