package com.eims.api.repository;

import com.eims.api.entity.SystemSetting;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemSettingRepository extends JpaRepository<SystemSetting, String> {
    List<SystemSetting> findAllByOrderBySettingKeyAsc();
}
