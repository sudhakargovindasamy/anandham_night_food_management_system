package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.AssignmentHistory;
import com.anandham.foodmonitor.entity.AssignmentType;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AssignmentHistoryRepository
        extends JpaRepository<AssignmentHistory, Long>, JpaSpecificationExecutor<AssignmentHistory> {

    default List<AssignmentHistory> search(
            LocalDate fromDate,
            LocalDate toDate,
            Long memberId,
            AssignmentType assignmentType) {
        Specification<AssignmentHistory> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("assignmentDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("assignmentDate"), toDate));
            }
            if (memberId != null) {
                predicates.add(cb.equal(root.get("member").get("id"), memberId));
            }
            if (assignmentType != null) {
                predicates.add(cb.equal(root.get("assignmentType"), assignmentType));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return findAll(
                spec,
                Sort.by(
                        Sort.Order.desc("assignmentDate"),
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")));
    }
}
