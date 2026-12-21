package com.eims.api.repository;

import com.eims.api.entity.Employee;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<Employee, Integer> {
    List<Employee> findByDeletedAtIsNullOrderByIdAsc();
    List<Employee> findAllByOrderByIdAsc();
    Optional<Employee> findByEmployeeCodeIgnoreCase(String employeeCode);
}
