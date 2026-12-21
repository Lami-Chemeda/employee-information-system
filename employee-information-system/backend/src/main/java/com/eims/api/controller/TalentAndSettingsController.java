package com.eims.api.controller;

import com.eims.api.dto.Dtos.*;
import com.eims.api.entity.*;
import com.eims.api.security.UserPrincipal;
import com.eims.api.service.GovernanceService;
import com.eims.api.service.PerformanceAndDocService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "Performance, Documents & Settings", description = "5-criteria performance reviews, document vault, notifications, announcements, settings & Ethiopian tax brackets")
public class TalentAndSettingsController {

    private final PerformanceAndDocService talentService;
    private final GovernanceService governanceService;

    public TalentAndSettingsController(PerformanceAndDocService talentService,
                                       GovernanceService governanceService) {
        this.talentService = talentService;
        this.governanceService = governanceService;
    }

    // ---- Performance Reviews ----
    @GetMapping("/reviews")
    public List<Map<String, Object>> listReviews(@AuthenticationPrincipal UserPrincipal principal) {
        return talentService.listReviews(principal.role(), principal.employeeId());
    }

    @PostMapping("/reviews")
    @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')")
    public PerformanceReview addReview(@AuthenticationPrincipal UserPrincipal principal,
                                       @Valid @RequestBody ReviewDto dto) {
        return talentService.addReview(principal.username(), principal.role(), principal.employeeId(), dto);
    }

    @PostMapping("/reviews/{id}/acknowledge")
    public Map<String, String> acknowledgeReview(@AuthenticationPrincipal UserPrincipal principal,
                                                 @PathVariable Long id) {
        talentService.acknowledgeReview(principal.username(), principal.employeeId(), id);
        return Map.of("message", "Performance review acknowledged.");
    }

    // ---- Documents ----
    @GetMapping("/documents")
    public List<Map<String, Object>> listDocuments(@AuthenticationPrincipal UserPrincipal principal) {
        return talentService.listDocuments(principal.role(), principal.employeeId());
    }

    @PostMapping("/documents")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public EmployeeDocument addDocument(@AuthenticationPrincipal UserPrincipal principal,
                                        @Valid @RequestBody DocumentDto dto) {
        return talentService.addDocument(principal.username(), dto);
    }

    @DeleteMapping("/documents/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, String> deleteDocument(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable Long id) {
        talentService.deleteDocument(principal.username(), id);
        return Map.of("message", "Document metadata removed.");
    }

    // ---- Notifications ----
    @GetMapping("/notifications")
    public List<Notification> listNotifications(@AuthenticationPrincipal UserPrincipal principal,
                                                @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return governanceService.listNotifications(principal.username(), unreadOnly);
    }

    @PostMapping("/notifications/{id}/read")
    public Map<String, String> markNotificationRead(@AuthenticationPrincipal UserPrincipal principal,
                                                    @PathVariable Long id) {
        governanceService.markNotificationRead(principal.username(), id);
        return Map.of("message", "Marked as read.");
    }

    @PostMapping("/notifications/read-all")
    public Map<String, String> markAllRead(@AuthenticationPrincipal UserPrincipal principal) {
        governanceService.markAllRead(principal.username());
        return Map.of("message", "All notifications marked as read.");
    }

    // ---- Announcements ----
    @GetMapping("/announcements")
    public List<Announcement> listAnnouncements(@AuthenticationPrincipal UserPrincipal principal) {
        return governanceService.listAnnouncements(principal.role());
    }

    @PostMapping("/announcements")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Announcement publishAnnouncement(@AuthenticationPrincipal UserPrincipal principal,
                                            @Valid @RequestBody AnnouncementDto dto) {
        return governanceService.publishAnnouncement(principal.username(), dto);
    }

    @DeleteMapping("/announcements/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, String> deleteAnnouncement(@AuthenticationPrincipal UserPrincipal principal,
                                                  @PathVariable Long id) {
        governanceService.deleteAnnouncement(principal.username(), id);
        return Map.of("message", "Announcement deleted.");
    }

    // ---- System Settings & Tax Brackets ----
    @GetMapping("/settings")
    public List<SystemSetting> settings() {
        return governanceService.listSettings();
    }

    @PutMapping("/settings/{key}")
    @PreAuthorize("hasRole('ADMIN')")
    public SystemSetting saveSetting(@AuthenticationPrincipal UserPrincipal principal,
                                     @PathVariable String key,
                                     @Valid @RequestBody SettingDto dto) {
        return governanceService.saveSetting(principal.username(), key, dto);
    }

    @GetMapping("/settings/tax-brackets")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public List<TaxBracket> taxBrackets() {
        return governanceService.listTaxBrackets();
    }

    @PutMapping("/settings/tax-brackets/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public TaxBracket saveTaxBracket(@AuthenticationPrincipal UserPrincipal principal,
                                     @PathVariable Integer id,
                                     @Valid @RequestBody TaxBracketDto dto) {
        return governanceService.saveTaxBracket(principal.username(), id, dto);
    }
}
