package com.eims.api.repository;

import com.eims.api.entity.WorkShift;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkShiftRepository extends JpaRepository<WorkShift, Integer> {
    Optional<WorkShift> findFirstByOrderByIdAsc();
}
