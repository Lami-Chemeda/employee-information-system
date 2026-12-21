package com.eims.api.repository;

import com.eims.api.entity.Notification;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientUsernameOrderByReadAscIdDesc(String username);
    List<Notification> findByRecipientUsernameAndReadFalseOrderByIdDesc(String username);
    long countByRecipientUsernameAndReadFalse(String username);
}
