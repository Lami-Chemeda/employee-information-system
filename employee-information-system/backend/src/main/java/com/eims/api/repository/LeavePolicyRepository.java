package com.eims.api.repository;

import com.eims.api.entity.LeavePolicy;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeavePolicyRepository extends JpaRepository<LeavePolicy, String> {
    List<LeavePolicy> findByActiveTrueOrderByCodeAsc();
    List<LeavePolicy> findAllByOrderByCodeAsc();
}
