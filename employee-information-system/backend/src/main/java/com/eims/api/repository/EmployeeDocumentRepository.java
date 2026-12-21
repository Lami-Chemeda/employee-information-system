package com.eims.api.repository;

import com.eims.api.entity.EmployeeDocument;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeDocumentRepository extends JpaRepository<EmployeeDocument, Long> {
    List<EmployeeDocument> findAllByOrderByIdDesc();
    List<EmployeeDocument> findByEmployeeIdOrderByIdDesc(Integer employeeId);
    long countByExpiryDateIsNotNullAndExpiryDateLessThanEqual(LocalDate cutoff);
    long countByEmployeeIdAndExpiryDateIsNotNullAndExpiryDateLessThanEqual(Integer employeeId, LocalDate cutoff);
    boolean existsByEmployeeId(Integer employeeId);
}
