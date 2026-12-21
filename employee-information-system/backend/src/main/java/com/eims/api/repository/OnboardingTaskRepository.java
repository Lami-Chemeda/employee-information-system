package com.eims.api.repository;

import com.eims.api.entity.OnboardingTask;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OnboardingTaskRepository extends JpaRepository<OnboardingTask, Long> {
    List<OnboardingTask> findByEmployeeIdOrderByCompletedAscIdAsc(Integer employeeId);
    void deleteByEmployeeId(Integer employeeId);
}
