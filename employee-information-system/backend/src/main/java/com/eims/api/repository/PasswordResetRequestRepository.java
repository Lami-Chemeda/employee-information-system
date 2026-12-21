package com.eims.api.repository;

import com.eims.api.entity.PasswordResetRequest;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetRequestRepository extends JpaRepository<PasswordResetRequest, Long> {
    List<PasswordResetRequest> findAllByOrderByIdDesc();
    List<PasswordResetRequest> findByStatusOrderByIdDesc(String status);
    List<PasswordResetRequest> findByUsernameAndStatusIn(String username, Collection<String> statuses);
    boolean existsByUsernameAndStatus(String username, String status);
    Optional<PasswordResetRequest> findTopByUsernameAndStatusOrderByIdDesc(String username, String status);
}
