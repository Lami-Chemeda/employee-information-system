package com.eims.api.service;

import com.eims.api.dto.Dtos.AnnouncementDto;
import com.eims.api.dto.Dtos.SettingDto;
import com.eims.api.dto.Dtos.TaxBracketDto;
import com.eims.api.entity.Announcement;
import com.eims.api.entity.AuditEvent;
import com.eims.api.entity.HrUser;
import com.eims.api.entity.Notification;
import com.eims.api.entity.SystemSetting;
import com.eims.api.entity.TaxBracket;
import com.eims.api.repository.AnnouncementRepository;
import com.eims.api.repository.AuditEventRepository;
import com.eims.api.repository.HrUserRepository;
import com.eims.api.repository.NotificationRepository;
import com.eims.api.repository.SystemSettingRepository;
import com.eims.api.repository.TaxBracketRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GovernanceService {
    private final AuditEventRepository auditRepo;
    private final NotificationRepository notificationRepo;
    private final AnnouncementRepository announcementRepo;
    private final SystemSettingRepository settingRepo;
    private final TaxBracketRepository taxBracketRepo;
    private final HrUserRepository userRepo;

    public GovernanceService(
            AuditEventRepository auditRepo,
            NotificationRepository notificationRepo,
            AnnouncementRepository announcementRepo,
            SystemSettingRepository settingRepo,
            TaxBracketRepository taxBracketRepo,
            HrUserRepository userRepo) {
        this.auditRepo = auditRepo;
        this.notificationRepo = notificationRepo;
        this.announcementRepo = announcementRepo;
        this.settingRepo = settingRepo;
        this.taxBracketRepo = taxBracketRepo;
        this.userRepo = userRepo;
    }

    public record PayrollPolicy(
            String organizationName,
            String currencySymbol,
            BigDecimal workingDaysPerMonth,
            BigDecimal monthlyHours,
            BigDecimal overtimeMultiplier,
            BigDecimal employeePensionRate,
            BigDecimal employerPensionRate,
            List<TaxBracket> brackets
    ) {}

    public void audit(String actor, String action, String module, String target, String outcome, String details) {
        AuditEvent ev = new AuditEvent();
        ev.setActor(actor);
        ev.setAction(action);
        ev.setModule(module);
        ev.setTarget(target);
        ev.setOutcome(outcome);
        ev.setDetails(details == null ? "" : (details.length() > 500 ? details.substring(0, 500) : details));
        auditRepo.save(ev);
    }

    public void notifyUser(String username, String category, String title, String message, String targetView) {
        if (username == null || username.isBlank()) return;
        Notification n = new Notification();
        n.setRecipientUsername(username);
        n.setCategory(category);
        n.setTitle(title.length() > 140 ? title.substring(0, 140) : title);
        n.setMessage(message.length() > 400 ? message.substring(0, 400) : message);
        n.setTargetView(targetView);
        notificationRepo.save(n);
    }

    public void notifyEmployee(Integer employeeId, String category, String title, String message, String targetView) {
        if (employeeId == null) return;
        userRepo.findByEmployeeId(employeeId)
                .filter(HrUser::isActive)
                .ifPresent(u -> notifyUser(u.getUsername(), category, title, message, targetView));
    }

    public void notifyRole(String role, String category, String title, String message, String targetView) {
        for (HrUser u : userRepo.findByRoleAndActiveTrue(role)) {
            notifyUser(u.getUsername(), category, title, message, targetView);
        }
    }

    public PayrollPolicy loadPayrollPolicy() {
        Map<String, String> map = settingRepo.findAll().stream()
                .collect(Collectors.toMap(SystemSetting::getSettingKey, SystemSetting::getSettingValue));
        List<TaxBracket> brackets = taxBracketRepo.findByActiveTrueOrderByMinIncomeAsc();
        return new PayrollPolicy(
                map.getOrDefault("organization_name", "Employee Information System"),
                map.getOrDefault("currency_symbol", "ETB"),
                new BigDecimal(map.getOrDefault("working_days_per_month", "22")),
                new BigDecimal(map.getOrDefault("monthly_hours", "160")),
                new BigDecimal(map.getOrDefault("overtime_multiplier", "1.50")),
                new BigDecimal(map.getOrDefault("employee_pension_rate", "7.00")),
                new BigDecimal(map.getOrDefault("employer_pension_rate", "11.00")),
                brackets);
    }

    public List<SystemSetting> listSettings() {
        return settingRepo.findAllByOrderBySettingKeyAsc();
    }

    @Transactional
    public SystemSetting saveSetting(String actor, String key, SettingDto dto) {
        if ("reset_code_validity_minutes".equals(key)) {
            try {
                int minutes = Integer.parseInt(dto.settingValue().trim());
                if (minutes < 1 || minutes > 1440) {
                    throw new IllegalArgumentException("Reset code validity must be between 1 and 1440 minutes.");
                }
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Reset code validity must be a whole number of minutes.");
            }
        }
        SystemSetting setting = settingRepo.findById(key).orElseGet(() -> {
            SystemSetting s = new SystemSetting();
            s.setSettingKey(key);
            return s;
        });
        String prev = setting.getSettingValue();
        setting.setSettingValue(dto.settingValue().trim());
        if (dto.description() != null && !dto.description().isBlank()) {
            setting.setDescription(dto.description().trim());
        }
        setting.setUpdatedBy(actor);
        SystemSetting saved = settingRepo.save(setting);
        audit(actor, "SETTING_UPDATED", "SETTINGS", key, "SUCCESS",
                (prev == null ? "" : prev) + " -> " + saved.getSettingValue());
        return saved;
    }

    public List<TaxBracket> listTaxBrackets() {
        return taxBracketRepo.findAllByOrderByMinIncomeAsc();
    }

    @Transactional
    public TaxBracket saveTaxBracket(String actor, Integer id, TaxBracketDto dto) {
        if (dto.maxIncome() != null && dto.maxIncome().compareTo(dto.minIncome()) < 0) {
            throw new IllegalArgumentException("Max income cannot be less than min income.");
        }
        if (dto.ratePercent().compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Tax rate cannot exceed 100%.");
        }
        TaxBracket bracket = id == null ? new TaxBracket() : taxBracketRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Tax bracket not found."));
        bracket.setMinIncome(dto.minIncome());
        bracket.setMaxIncome(dto.maxIncome());
        bracket.setRatePercent(dto.ratePercent());
        bracket.setDeductionAmount(dto.deductionAmount());
        bracket.setActive(dto.active());
        TaxBracket saved = taxBracketRepo.save(bracket);
        audit(actor, "TAX_BRACKET_SAVED", "SETTINGS", "tax_bracket:" + saved.getId(), "SUCCESS",
                dto.minIncome() + ".." + dto.maxIncome() + " @ " + dto.ratePercent() + "%");
        return saved;
    }

    public List<Notification> listNotifications(String username, boolean unreadOnly) {
        return unreadOnly
                ? notificationRepo.findByRecipientUsernameAndReadFalseOrderByIdDesc(username)
                : notificationRepo.findByRecipientUsernameOrderByReadAscIdDesc(username);
    }

    @Transactional
    public void markNotificationRead(String username, Long id) {
        Notification n = notificationRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found."));
        if (!n.getRecipientUsername().equals(username)) {
            throw new IllegalArgumentException("Notification does not belong to you.");
        }
        n.setRead(true);
        notificationRepo.save(n);
    }

    @Transactional
    public void markAllRead(String username) {
        List<Notification> unread = notificationRepo.findByRecipientUsernameAndReadFalseOrderByIdDesc(username);
        unread.forEach(n -> n.setRead(true));
        notificationRepo.saveAll(unread);
    }

    public List<Announcement> listAnnouncements(String role) {
        List<Announcement> all = announcementRepo.findAllByOrderByPublishDateDescIdDesc();
        if ("ADMIN".equals(role) || "HR".equals(role)) {
            return all;
        }
        LocalDate today = LocalDate.now();
        return all.stream()
                .filter(a -> !a.getPublishDate().isAfter(today))
                .filter(a -> a.getExpiryDate() == null || !a.getExpiryDate().isBefore(today))
                .filter(a -> "ALL".equals(a.getAudienceRole()) || role.equals(a.getAudienceRole()))
                .toList();
    }

    @Transactional
    public Announcement publishAnnouncement(String actor, AnnouncementDto dto) {
        if (!Set.of("ALL", "STAFF", "MANAGER", "HR", "ADMIN").contains(dto.audienceRole())) {
            throw new IllegalArgumentException("Invalid audience role.");
        }
        if (dto.expiryDate() != null && dto.expiryDate().isBefore(dto.publishDate())) {
            throw new IllegalArgumentException("Expiry date cannot be before publish date.");
        }
        Announcement a = new Announcement();
        a.setTitle(dto.title().trim());
        a.setBody(dto.body().trim());
        a.setAudienceRole(dto.audienceRole());
        a.setPublishDate(dto.publishDate());
        a.setExpiryDate(dto.expiryDate());
        a.setCreatedBy(actor);
        Announcement saved = announcementRepo.save(a);
        audit(actor, "ANNOUNCEMENT_PUBLISHED", "ANNOUNCEMENTS", dto.audienceRole(), "SUCCESS", dto.title());
        return saved;
    }

    @Transactional
    public void deleteAnnouncement(String actor, Long id) {
        if (!announcementRepo.existsById(id)) {
            throw new IllegalArgumentException("Announcement not found.");
        }
        announcementRepo.deleteById(id);
        audit(actor, "ANNOUNCEMENT_DELETED", "ANNOUNCEMENTS", "announcement:" + id, "SUCCESS", "");
    }

    public Page<AuditEvent> listAuditEvents(String action, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.max(10, Math.min(200, size)));
        if (action == null || action.isBlank() || "ALL".equalsIgnoreCase(action)) {
            return auditRepo.findAllByOrderByIdDesc(pageable);
        }
        return auditRepo.findByActionOrderByIdDesc(action, pageable);
    }
}
