package com.eims.api.repository;

import com.eims.api.entity.PayrollRun;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PayrollRunRepository extends JpaRepository<PayrollRun, Integer> {
    Optional<PayrollRun> findByPayYearAndPayMonth(int payYear, int payMonth);
    List<PayrollRun> findAllByOrderByPayYearDescPayMonthDesc();
}
