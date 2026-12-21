package com.eims.api.repository;

import com.eims.api.entity.SalaryHistory;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalaryHistoryRepository extends JpaRepository<SalaryHistory, Long> {
    List<SalaryHistory> findTop500ByOrderByIdDesc();
    List<SalaryHistory> findByEmployeeIdOrderByIdDesc(Integer employeeId);
    Optional<SalaryHistory> findTopByEmployeeIdAndEffectiveDateLessThanEqualOrderByEffectiveDateDescIdDesc(
            Integer employeeId, LocalDate effectiveDate);
    boolean existsByEmployeeId(Integer employeeId);
}
