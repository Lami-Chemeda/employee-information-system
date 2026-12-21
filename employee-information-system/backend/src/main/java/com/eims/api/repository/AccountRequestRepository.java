package com.eims.api.repository;

import com.eims.api.entity.AccountRequest;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRequestRepository extends JpaRepository<AccountRequest, Long> {
    Optional<AccountRequest> findTopByUsernameOrderByIdDesc(String username);
    boolean existsByUsernameAndStatus(String username, String status);
    List<AccountRequest> findByStatusOrderByIdDesc(String status);
    List<AccountRequest> findAllByOrderByIdDesc();
    long countByStatus(String status);
}
