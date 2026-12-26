package com.eims.api.service;

import com.eims.api.dto.Dtos.ApproveAccountRequest;
import com.eims.api.dto.Dtos.AuthResponse;
import com.eims.api.dto.Dtos.ChangePasswordRequest;
import com.eims.api.dto.Dtos.CompleteResetPasswordRequest;
import com.eims.api.dto.Dtos.ForgotPasswordRequest;
import com.eims.api.dto.Dtos.LoginRequest;
import com.eims.api.dto.Dtos.RegisterRequest;
import com.eims.api.dto.Dtos.UpsertUserRequest;
import com.eims.api.entity.AccountRequest;
import com.eims.api.entity.Employee;
import com.eims.api.entity.HrProfile;
import com.eims.api.entity.HrUser;
import com.eims.api.entity.PasswordResetRequest;
import com.eims.api.entity.SystemSetting;
import com.eims.api.repository.AccountRequestRepository;
import com.eims.api.repository.EmployeeRepository;
import com.eims.api.repository.HrProfileRepository;
import com.eims.api.repository.HrUserRepository;
import com.eims.api.repository.PasswordResetRequestRepository;
import com.eims.api.repository.SystemSettingRepository;
import com.eims.api.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Set<String> VALID_ROLES = Set.of("STAFF", "MANAGER", "HR", "ADMIN");
    private static final String RESET_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int RESET_CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final HrUserRepository userRepo;
    private final AccountRequestRepository requestRepo;
    private final PasswordResetRequestRepository passwordResetRepo;
    private final SystemSettingRepository settingRepo;
    private final EmployeeRepository employeeRepo;
    private final HrProfileRepository profileRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final GovernanceService governance;
    private final EmailNotificationService emailService;
    private final FaceBiometricService faceBiometricService;
    private final boolean allowInlineResetCode;

    public AuthService(
            HrUserRepository userRepo,
            AccountRequestRepository requestRepo,
            PasswordResetRequestRepository passwordResetRepo,
            SystemSettingRepository settingRepo,
            EmployeeRepository employeeRepo,
            HrProfileRepository profileRepo,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            GovernanceService governance,
            EmailNotificationService emailService,
            FaceBiometricService faceBiometricService,
            @Value("${eis.security.allow-inline-reset-code:true}") boolean allowInlineResetCode) {
        this.userRepo = userRepo;
        this.requestRepo = requestRepo;
        this.passwordResetRepo = passwordResetRepo;
        this.settingRepo = settingRepo;
        this.employeeRepo = employeeRepo;
        this.profileRepo = profileRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.governance = governance;
        this.emailService = emailService;
        this.faceBiometricService = faceBiometricService;
        this.allowInlineResetCode = allowInlineResetCode;
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        String username = req.username().trim();
        HrUser user = userRepo.findById(username).orElse(null);
        if (user == null) {
            AccountRequest pendingOrRejected = requestRepo.findTopByUsernameOrderByIdDesc(username).orElse(null);
            if (pendingOrRejected != null) {
                if ("PENDING".equals(pendingOrRejected.getStatus())) {
                    throw new IllegalArgumentException("Your account is pending administrator verification and approval.");
                }
                if ("REJECTED".equals(pendingOrRejected.getStatus())) {
                    String note = pendingOrRejected.getDecisionNote();
                    throw new IllegalArgumentException(note == null || note.isBlank()
                            ? "Your account registration request was rejected."
                            : "Your account registration request was rejected: " + note);
                }
            }
            throw new IllegalArgumentException("Invalid credentials or account not approved.");
        }
        if (!user.isActive() || !verifyAndUpgradePassword(user, req.password())) {
            throw new IllegalArgumentException("Invalid credentials or account is inactive.");
        }
        if (!"ADMIN".equals(user.getRole()) && user.getEmployeeId() == null) {
            throw new IllegalArgumentException("This account needs an employee link before signing in.");
        }
        String token = jwtService.issueToken(user.getUsername(), user.getRole(), user.getEmployeeId());
        governance.audit(username, "LOGIN_SUCCESS", "SECURITY", username, "SUCCESS", user.getRole());
        return new AuthResponse(token, user.getUsername(), user.getRole(),
                user.getEmployeeId(), user.isMustChangePassword());
    }

    @Transactional
    public AccountRequest register(RegisterRequest req) {
        String username = req.username().trim();
        String role = req.requestedRole().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("STAFF", "MANAGER", "HR").contains(role)) {
            throw new IllegalArgumentException("Self-registration is available for STAFF, MANAGER, or HR roles.");
        }
        if (userRepo.existsById(username)) {
            throw new IllegalArgumentException("Username is already registered.");
        }
        if (requestRepo.existsByUsernameAndStatus(username, "PENDING")) {
            throw new IllegalArgumentException("A pending registration already exists for this username.");
        }
        AccountRequest entity = new AccountRequest();
        entity.setUsername(username);
        entity.setPasswordHash(passwordEncoder.encode(req.password()));
        entity.setEmployeeCode(req.employeeCode() == null ? "" : req.employeeCode().trim().toUpperCase(Locale.ROOT));
        entity.setFullName(req.fullName().trim());
        entity.setEmail(req.email().trim());
        entity.setPhone(req.phone().trim());
        entity.setRequestedRole(role);
        entity.setStatus("PENDING");
        AccountRequest saved = requestRepo.save(entity);
        governance.notifyRole("ADMIN", "ACTION", "New account registration",
                entity.getFullName() + " (" + username + ") requested a " + role + " account.",
                "account-requests");
        governance.audit(username, "ACCOUNT_REQUEST_SUBMITTED", "SECURITY", username, "SUCCESS", role);
        return saved;
    }

    public List<AccountRequest> listRequests(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
            return requestRepo.findAllByOrderByIdDesc();
        }
        return requestRepo.findByStatusOrderByIdDesc(status.trim().toUpperCase(Locale.ROOT));
    }

    @Transactional
    public void approveRequest(String adminUsername, Long requestId, ApproveAccountRequest dto) {
        AccountRequest req = requestRepo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Account request not found."));
        if (!"PENDING".equals(req.getStatus())) {
            throw new IllegalArgumentException("Only PENDING requests can be approved.");
        }
        String role = dto.assignedRole().trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(role)) {
            throw new IllegalArgumentException("Invalid role.");
        }
        if (!"ADMIN".equals(role) && dto.employeeId() == null) {
            throw new IllegalArgumentException("Link an employee record for non-ADMIN roles.");
        }
        if (userRepo.existsById(req.getUsername())) {
            throw new IllegalArgumentException("Username already exists.");
        }
        if (dto.employeeId() != null) {
            if (!employeeRepo.existsById(dto.employeeId())) {
                throw new IllegalArgumentException("Selected employee does not exist.");
            }
            if (userRepo.existsByEmployeeId(dto.employeeId())) {
                throw new IllegalArgumentException("Employee is already linked to another login account.");
            }
        }

        HrUser user = new HrUser();
        user.setUsername(req.getUsername());
        user.setPasswordHash(req.getPasswordHash());
        user.setRole(role);
        user.setEmployeeId(dto.employeeId());
        user.setActive(true);
        user.setMustChangePassword(false);
        userRepo.save(user);

        req.setStatus("APPROVED");
        req.setEmployeeId(dto.employeeId());
        req.setRequestedRole(role);
        req.setDecisionNote(dto.note() == null ? "" : dto.note().trim());
        req.setReviewedBy(adminUsername);
        req.setReviewedAt(Instant.now());
        requestRepo.save(req);

        governance.notifyUser(user.getUsername(), "OK", "Account approved",
                "Welcome! Your " + role + " account has been approved.", "dashboard");
        governance.audit(adminUsername, "ACCOUNT_REQUEST_APPROVED", "SECURITY", user.getUsername(),
                "SUCCESS", "role=" + role + " emp=" + dto.employeeId());
    }

    @Transactional
    public void rejectRequest(String adminUsername, Long requestId, String note) {
        AccountRequest req = requestRepo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Account request not found."));
        if (!"PENDING".equals(req.getStatus())) {
            throw new IllegalArgumentException("Only PENDING requests can be rejected.");
        }
        req.setStatus("REJECTED");
        req.setDecisionNote(note.trim());
        req.setReviewedBy(adminUsername);
        req.setReviewedAt(Instant.now());
        requestRepo.save(req);
        governance.audit(adminUsername, "ACCOUNT_REQUEST_REJECTED", "SECURITY",
                "request:" + requestId, "SUCCESS", note.trim());
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest req) {
        HrUser user = userRepo.findById(username)
                .orElseThrow(() -> new IllegalArgumentException("Account not found."));
        if (!matchesPassword(req.currentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw new IllegalArgumentException("New password must differ from current password.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setMustChangePassword(false);
        userRepo.save(user);
        governance.audit(username, "PASSWORD_CHANGED", "SECURITY", username, "SUCCESS", "");
    }

    @Transactional
    public Map<String, Object> requestPasswordReset(ForgotPasswordRequest req) {
        String username = req.username().trim();
        String contact = req.contactInfo().trim();
        HrUser user = userRepo.findById(username)
                .orElseThrow(() -> new IllegalArgumentException("No active account found for that username."));
        if (!user.isActive()) {
            throw new IllegalArgumentException("Account is inactive. Contact an administrator.");
        }
        if (user.getEmployeeId() == null || !faceBiometricService.matches(user.getEmployeeId(), req.faceDescriptor())) {
            throw new IllegalArgumentException("Face verification failed. Check the camera and try again, or contact HR for help.");
        }
        String targetEmail = contact.contains("@") ? contact : "";
        if (user.getEmployeeId() != null) {
            Employee emp = employeeRepo.findById(user.getEmployeeId()).orElse(null);
            HrProfile profile = profileRepo.findById(user.getEmployeeId()).orElse(null);
            String phone = emp != null && emp.getPhone() != null ? emp.getPhone().trim() : "";
            String email = profile != null && profile.getEmail() != null ? profile.getEmail().trim() : "";
            boolean hasContact = !phone.isEmpty() || !email.isEmpty();
            boolean matches = (!phone.isEmpty() && phone.equalsIgnoreCase(contact))
                    || (!email.isEmpty() && email.equalsIgnoreCase(contact));
            if (hasContact && !matches) {
                throw new IllegalArgumentException("Email or phone does not match our employee records.");
            }
            if (!email.isEmpty()) {
                targetEmail = email;
            }
        }
        for (PasswordResetRequest old : passwordResetRepo.findByUsernameAndStatusIn(
                username, List.of("PENDING", "APPROVED"))) {
            old.setStatus("SUPERSEDED");
            old.setTokenHash("");
            passwordResetRepo.save(old);
        }

        String otp = generateResetCode();
        int validityMinutes = resetCodeValidityMinutes();
        Instant expiresAt = Instant.now().plusSeconds(validityMinutes * 60L);

        PasswordResetRequest entity = new PasswordResetRequest();
        entity.setUsername(username);
        entity.setContactInfo(contact);
        entity.setReason(req.reason() == null ? "" : req.reason().trim());
        entity.setStatus("APPROVED");
        entity.setTokenHash(passwordEncoder.encode(otp));
        entity.setExpiresAt(expiresAt);
        entity.setReviewedBy("SYSTEM_OTP");
        entity.setReviewedAt(Instant.now());
        PasswordResetRequest saved = passwordResetRepo.save(entity);

        boolean emailed = emailService != null && emailService.sendResetCode(targetEmail, username, otp, validityMinutes);
        if (!emailed && !allowInlineResetCode) {
            throw new IllegalStateException("Could not deliver the reset code to the registered email. Contact HR for assistance.");
        }
        governance.notifyRole("ADMIN", "INFO", "Password reset code issued",
                username + " generated a self-service 8-letter password reset code (" + contact + ").",
                "account-requests");
        governance.audit(username, "PASSWORD_RESET_OTP_ISSUED", "SECURITY", username, "SUCCESS",
                emailed ? "EMAIL:" + targetEmail : "INLINE_OTP:" + contact);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", saved.getId());
        out.put("username", saved.getUsername());
        out.put("status", saved.getStatus());
        out.put("expiresAt", expiresAt);
        out.put("validityMinutes", validityMinutes);
        out.put("deliveryChannel", emailed ? "EMAIL" : "ON_SCREEN");
        if (emailed) {
            out.put("message", "An 8-letter verification code was sent to your registered email (" + targetEmail + "). Enter it below to set your new password.");
        } else {
            out.put("message", "Verification code generated. Use the 8-letter code below to set your new password.");
            if (allowInlineResetCode) {
                out.put("verificationCode", otp);
            }
        }
        return out;
    }

    public List<PasswordResetRequest> listPasswordResets(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
            return passwordResetRepo.findAllByOrderByIdDesc();
        }
        return passwordResetRepo.findByStatusOrderByIdDesc(status.trim().toUpperCase(Locale.ROOT));
    }

    @Transactional
    public Map<String, Object> approvePasswordReset(String adminUsername, Long requestId) {
        PasswordResetRequest req = passwordResetRepo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Password reset request not found."));
        if (!"PENDING".equals(req.getStatus())) {
            throw new IllegalArgumentException("Only PENDING reset requests can be approved.");
        }
        String rawCode = generateResetCode();
        Instant expiresAt = Instant.now().plusSeconds(resetCodeValidityMinutes() * 60L);

        req.setStatus("APPROVED");
        req.setTokenHash(passwordEncoder.encode(rawCode));
        req.setExpiresAt(expiresAt);
        req.setReviewedBy(adminUsername);
        req.setReviewedAt(Instant.now());
        passwordResetRepo.save(req);

        governance.audit(adminUsername, "PASSWORD_RESET_APPROVED", "SECURITY", req.getUsername(),
                "SUCCESS", "request:" + requestId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", req.getId());
        out.put("username", req.getUsername());
        out.put("resetCode", rawCode);
        out.put("expiresAt", expiresAt);
        return out;
    }

    @Transactional
    public void rejectPasswordReset(String adminUsername, Long requestId, String note) {
        PasswordResetRequest req = passwordResetRepo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Password reset request not found."));
        if (!"PENDING".equals(req.getStatus())) {
            throw new IllegalArgumentException("Only PENDING reset requests can be rejected.");
        }
        req.setStatus("REJECTED");
        req.setReviewedBy(adminUsername);
        req.setReviewedAt(Instant.now());
        passwordResetRepo.save(req);
        governance.audit(adminUsername, "PASSWORD_RESET_REJECTED", "SECURITY",
                req.getUsername(), "SUCCESS", note == null ? "" : note.trim());
    }

    @Transactional
    public void completePasswordReset(CompleteResetPasswordRequest req) {
        String username = req.username().trim();
        String code = req.resetCode().trim().toUpperCase(Locale.ROOT);
        HrUser user = userRepo.findById(username)
                .orElseThrow(() -> new IllegalArgumentException("Account not found."));
        PasswordResetRequest resetReq = passwordResetRepo
                .findTopByUsernameAndStatusOrderByIdDesc(username, "APPROVED")
                .orElseThrow(() -> new IllegalArgumentException(
                        "No approved reset code found. Submit a reset request and ask your administrator for a code."));
        if (resetReq.getExpiresAt() == null || Instant.now().isAfter(resetReq.getExpiresAt())) {
            resetReq.setStatus("EXPIRED");
            passwordResetRepo.save(resetReq);
            throw new IllegalArgumentException("Reset code has expired. Please request a new one.");
        }
        if (!passwordEncoder.matches(code, resetReq.getTokenHash())) {
            throw new IllegalArgumentException("Invalid verification reset code.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setMustChangePassword(false);
        userRepo.save(user);

        resetReq.setStatus("COMPLETED");
        resetReq.setTokenHash("");
        passwordResetRepo.save(resetReq);
        governance.audit(username, "PASSWORD_RESET_COMPLETED", "SECURITY", username, "SUCCESS",
                "request:" + resetReq.getId());
    }

    public List<HrUser> listUsers() {
        return userRepo.findAll();
    }

    private int resetCodeValidityMinutes() {
        return settingRepo.findById("reset_code_validity_minutes")
                .map(SystemSetting::getSettingValue)
                .map(value -> {
                    try {
                        return Math.max(1, Math.min(1440, Integer.parseInt(value.trim())));
                    } catch (NumberFormatException ex) {
                        return 15;
                    }
                })
                .orElse(15);
    }

    private String generateResetCode() {
        StringBuilder code = new StringBuilder(RESET_CODE_LENGTH);
        for (int i = 0; i < RESET_CODE_LENGTH; i++) {
            code.append(RESET_ALPHABET.charAt(RANDOM.nextInt(RESET_ALPHABET.length())));
        }
        return code.toString();
    }

    @Transactional
    public HrUser upsertUser(String adminUsername, UpsertUserRequest req) {
        String username = req.username().trim();
        String role = req.role().trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(role) || (!"ADMIN".equals(role) && req.employeeId() == null)) {
            throw new IllegalArgumentException("Invalid role or missing employee link.");
        }
        if (username.equalsIgnoreCase(adminUsername)) {
            throw new IllegalArgumentException("You cannot modify your own account here.");
        }
        if (req.employeeId() != null && !employeeRepo.existsById(req.employeeId())) {
            throw new IllegalArgumentException("Employee not found.");
        }
        HrUser user = userRepo.findById(username).orElseGet(() -> {
            HrUser u = new HrUser();
            u.setUsername(username);
            return u;
        });
        user.setRole(role);
        user.setEmployeeId(req.employeeId());
        user.setActive(req.active());
        user.setPasswordHash(passwordEncoder.encode(req.temporaryPassword()));
        user.setMustChangePassword(true);
        HrUser saved = userRepo.save(user);
        governance.audit(adminUsername, "ACCOUNT_UPDATED", "SECURITY", username, "SUCCESS",
                "role=" + role + " active=" + req.active());
        return saved;
    }

    @Transactional
    public HrUser createEmployeeLogin(String adminUsername, String username, Integer employeeId, String temporaryPassword) {
        String normalized = username == null ? "" : username.trim();
        if (userRepo.existsById(normalized)) {
            throw new IllegalArgumentException("Login username is already in use. Choose a different username.");
        }
        if (userRepo.existsByEmployeeId(employeeId)) {
            throw new IllegalArgumentException("This employee already has a login account.");
        }
        return upsertUser(adminUsername, new UpsertUserRequest(normalized, "STAFF", employeeId, temporaryPassword, true));
    }

    private boolean verifyAndUpgradePassword(HrUser user, String rawPassword) {
        String stored = user.getPasswordHash();
        if (stored == null || stored.isBlank()) {
            return false;
        }
        if (stored.startsWith("$2a$") || stored.startsWith("$2b$") || stored.startsWith("$2y$")) {
            return passwordEncoder.matches(rawPassword, stored);
        }
        boolean matched = matchesLegacy(rawPassword, stored);
        if (matched) {
            user.setPasswordHash(passwordEncoder.encode(rawPassword));
            userRepo.save(user);
        }
        return matched;
    }

    private boolean matchesPassword(String rawPassword, String stored) {
        if (stored == null || stored.isBlank()) return false;
        if (stored.startsWith("$2a$") || stored.startsWith("$2b$") || stored.startsWith("$2y$")) {
            return passwordEncoder.matches(rawPassword, stored);
        }
        return matchesLegacy(rawPassword, stored);
    }

    private boolean matchesLegacy(String rawPassword, String stored) {
        if (!stored.startsWith("pbkdf2-sha256$")) {
            return MessageDigest.isEqual(
                    rawPassword.getBytes(StandardCharsets.UTF_8),
                    stored.getBytes(StandardCharsets.UTF_8));
        }
        try {
            String[] parts = stored.split("\\$", -1);
            if (parts.length != 4) return false;
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, iterations, 256);
            try {
                byte[] actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(spec).getEncoded();
                return MessageDigest.isEqual(expected, actual);
            } finally {
                spec.clearPassword();
            }
        } catch (Exception ex) {
            return false;
        }
    }
}
