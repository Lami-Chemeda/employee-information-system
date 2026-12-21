package com.eims.api.repository;

import com.eims.api.entity.HrProfile;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HrProfileRepository extends JpaRepository<HrProfile, Integer> {
    List<HrProfile> findByManagerId(Integer managerId);
    long countByDepartmentIdOrDepartmentIgnoreCase(Integer departmentId, String department);
}
