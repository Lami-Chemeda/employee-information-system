package com.eims.api.repository;

import com.eims.api.entity.HrUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HrUserRepository extends JpaRepository<HrUser, String> {
    Optional<HrUser> findByEmployeeId(Integer employeeId);
    List<HrUser> findByRoleAndActiveTrue(String role);
    boolean existsByEmployeeId(Integer employeeId);
}
