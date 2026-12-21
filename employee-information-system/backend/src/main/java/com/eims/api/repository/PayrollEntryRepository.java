package com.eims.api.repository;

import com.eims.api.entity.PayrollEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PayrollEntryRepository extends JpaRepository<PayrollEntry, Long> {
    List<PayrollEntry> findByRunIdOrderByEmployeeIdAsc(Integer runId);
    List<PayrollEntry> findByEmployeeIdOrderByIdDesc(Integer employeeId);
    void deleteByRunId(Integer runId);
    boolean existsByEmployeeId(Integer employeeId);
}
