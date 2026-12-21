package com.eims.api.repository;

import com.eims.api.entity.PerformanceReview;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerformanceReviewRepository extends JpaRepository<PerformanceReview, Long> {
    List<PerformanceReview> findAllByOrderByReviewedAtDescIdDesc();
    List<PerformanceReview> findByEmployeeIdOrderByReviewedAtDescIdDesc(Integer employeeId);
    List<PerformanceReview> findByEmployeeIdInOrderByReviewedAtDescIdDesc(List<Integer> employeeIds);
    long countByEmployeeIdAndStatus(Integer employeeId, String status);
    boolean existsByEmployeeId(Integer employeeId);
}
