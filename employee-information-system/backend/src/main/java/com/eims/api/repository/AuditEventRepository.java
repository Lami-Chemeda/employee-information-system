package com.eims.api.repository;

import com.eims.api.entity.AuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    Page<AuditEvent> findAllByOrderByIdDesc(Pageable pageable);
    Page<AuditEvent> findByActionOrderByIdDesc(String action, Pageable pageable);
}
