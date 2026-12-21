package com.eims.api.repository;

import com.eims.api.entity.Department;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, Integer> {
    List<Department> findAllByOrderByNameAsc();
    List<Department> findByActiveTrueOrderByNameAsc();
    long countByActiveTrue();
}
