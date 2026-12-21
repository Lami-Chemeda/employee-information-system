package com.eims.api.controller;

import com.eims.api.dto.Dtos.*;
import com.eims.api.entity.AccountRequest;
import com.eims.api.entity.AuditEvent;
import com.eims.api.entity.HrUser;
import com.eims.api.entity.PasswordResetRequest;
import com.eims.api.security.UserPrincipal;
import com.eims.api.service.AuthService;
import com.eims.api.service.GovernanceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "Authentication & Administration", description = "JWT auth, self-registration approvals, account management, and audit logs")
public class AuthAndAdminController {

    private final AuthService authService;
    private final GovernanceService governanceService;

    public AuthAndAdminController(AuthService authService, GovernanceService governanceService) {
        this.authService = authService;
        this.governanceService = governanceService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "Employee Information System API");
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @PostMapping("/auth/register")
    public Map<String, Object> register(@Valid @RequestBody RegisterRequest req) {
        AccountRequest created = authService.register(req);
        return Map.of(
                "id", created.getId(),
                "username", created.getUsername(),
                "status", created.getStatus(),
                "message", "Account request submitted. You can sign in once an administrator approves it."
        );
    }

    @GetMapping("/auth/me")
    public Map<String, Object> me(@AuthenticationPrincipal UserPrincipal principal) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("username", principal.username());
        out.put("role", principal.role());
        out.put("employeeId", principal.employeeId());
        out.put("active", principal.active());
        out.put("mustChangePassword", principal.mustChangePassword());
        return out;
    }

    @PostMapping("/auth/change-password")
    public Map<String, String> changePassword(@AuthenticationPrincipal UserPrincipal principal,
                                              @Valid @RequestBody ChangePasswordRequest req) {
        authService.changePassword(principal.username(), req);
        return Map.of("message", "Password updated.");
    }

    @PostMapping("/auth/forgot-password")
    public Map<String, Object> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        PasswordResetRequest created = authService.requestPasswordReset(req);
        return Map.of(
                "id", created.getId(),
                "username", created.getUsername(),
                "status", created.getStatus(),
                "message", "Reset request sent to administrators. Once approved, enter the 8-character reset code below."
        );
    }

    @PostMapping("/auth/reset-password")
    public Map<String, String> resetPassword(@Valid @RequestBody CompleteResetPasswordRequest req) {
        authService.completePasswordReset(req);
        return Map.of("message", "Password reset successful. You can now sign in with your new password.");
    }

    @GetMapping("/admin/password-resets")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Map<String, Object>> listPasswordResets(@RequestParam(required = false) String status) {
        return authService.listPasswordResets(status).stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("username", r.getUsername());
            m.put("contactInfo", r.getContactInfo());
            m.put("reason", r.getReason());
            m.put("status", r.getStatus());
            m.put("expiresAt", r.getExpiresAt());
            m.put("reviewedBy", r.getReviewedBy());
            m.put("reviewedAt", r.getReviewedAt());
            m.put("createdAt", r.getCreatedAt());
            return m;
        }).toList();
    }

    @PostMapping("/admin/password-resets/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> approvePasswordReset(@AuthenticationPrincipal UserPrincipal principal,
                                                    @PathVariable Long id) {
        return authService.approvePasswordReset(principal.username(), id);
    }

    @PostMapping("/admin/password-resets/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> rejectPasswordReset(@AuthenticationPrincipal UserPrincipal principal,
                                                   @PathVariable Long id,
                                                   @RequestBody(required = false) RejectAccountRequest dto) {
        authService.rejectPasswordReset(principal.username(), id, dto != null ? dto.note() : "");
        return Map.of("message", "Password reset request rejected.");
    }

    @GetMapping("/admin/account-requests")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Map<String, Object>> listAccountRequests(@RequestParam(required = false) String status) {
        return authService.listRequests(status).stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("username", r.getUsername());
            m.put("employeeCode", r.getEmployeeCode());
            m.put("fullName", r.getFullName());
            m.put("email", r.getEmail());
            m.put("phone", r.getPhone());
            m.put("requestedRole", r.getRequestedRole());
            m.put("status", r.getStatus());
            m.put("employeeId", r.getEmployeeId());
            m.put("reviewedBy", r.getReviewedBy());
            m.put("decisionNote", r.getDecisionNote());
            m.put("reviewedAt", r.getReviewedAt());
            m.put("createdAt", r.getCreatedAt());
            return m;
        }).toList();
    }

    @PostMapping("/admin/account-requests/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> approveRequest(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable Long id,
                                              @Valid @RequestBody ApproveAccountRequest dto) {
        authService.approveRequest(principal.username(), id, dto);
        return Map.of("message", "Account request approved and user activated.");
    }

    @PostMapping("/admin/account-requests/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> rejectRequest(@AuthenticationPrincipal UserPrincipal principal,
                                             @PathVariable Long id,
                                             @Valid @RequestBody RejectAccountRequest dto) {
        authService.rejectRequest(principal.username(), id, dto.note());
        return Map.of("message", "Account request rejected.");
    }

    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Map<String, Object>> listUsers() {
        return authService.listUsers().stream().map(AuthAndAdminController::toUserMap).toList();
    }

    @PostMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> upsertUser(@AuthenticationPrincipal UserPrincipal principal,
                                          @Valid @RequestBody UpsertUserRequest req) {
        return toUserMap(authService.upsertUser(principal.username(), req));
    }

    @GetMapping("/audit")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Page<AuditEvent> audit(@RequestParam(required = false) String action,
                                  @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "25") int size) {
        return governanceService.listAuditEvents(action, page, Math.min(Math.max(size, 1), 100));
    }

    private static Map<String, Object> toUserMap(HrUser u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("username", u.getUsername());
        m.put("role", u.getRole());
        m.put("employeeId", u.getEmployeeId());
        m.put("active", u.isActive());
        m.put("mustChangePassword", u.isMustChangePassword());
        return m;
    }
}
