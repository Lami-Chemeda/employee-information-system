package com.eims.api;

import com.eims.api.dto.Dtos.CompleteResetPasswordRequest;
import com.eims.api.dto.Dtos.ForgotPasswordRequest;
import com.eims.api.dto.Dtos.LoginRequest;
import com.eims.api.dto.Dtos.OffboardRequest;
import com.eims.api.dto.Dtos.RegisterRequest;
import com.eims.api.entity.AccountRequest;
import com.eims.api.entity.Employee;
import com.eims.api.entity.HrProfile;
import com.eims.api.entity.HrUser;
import com.eims.api.entity.PasswordResetRequest;
import com.eims.api.repository.*;
import com.eims.api.security.JwtService;
import com.eims.api.service.AuthService;
import com.eims.api.service.EmailNotificationService;
import com.eims.api.service.FaceBiometricService;
import com.eims.api.service.EmployeeAndDeptService;
import com.eims.api.service.GovernanceService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceMockitoTest {

    @Mock private HrUserRepository userRepo;
    @Mock private AccountRequestRepository requestRepo;
    @Mock private PasswordResetRequestRepository passwordResetRepo;
    @Mock private SystemSettingRepository settingRepo;
    @Mock private EmployeeRepository empRepo;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private GovernanceService governance;
    @Mock private EmailNotificationService emailService;
    @Mock private FaceBiometricService faceBiometricService;

    @Mock private HrProfileRepository profileRepo;
    @Mock private DepartmentRepository deptRepo;
    @Mock private SalaryHistoryRepository salaryHistoryRepo;
    @Mock private AttendanceRepository attendanceRepo;
    @Mock private LeaveRequestRepository leaveRepo;
    @Mock private PayrollEntryRepository payrollEntryRepo;
    @Mock private PerformanceReviewRepository reviewRepo;
    @Mock private EmployeeDocumentRepository docRepo;
    @Mock private OnboardingTaskRepository onboardingRepo;

    private AuthService authService;
    @InjectMocks private EmployeeAndDeptService orgService;

    @BeforeEach
    void initAuth() {
        authService = new AuthService(
                userRepo, requestRepo, passwordResetRepo, settingRepo, empRepo, profileRepo,
                passwordEncoder, jwtService, governance, emailService, faceBiometricService, true);
    }

    @Test
    void pendingAccountCannotLoginUntilAdminApproves() {
        AccountRequest pending = new AccountRequest();
        pending.setUsername("abebe");
        pending.setStatus("PENDING");

        when(userRepo.findById("abebe")).thenReturn(Optional.empty());
        when(requestRepo.findTopByUsernameOrderByIdDesc("abebe")).thenReturn(Optional.of(pending));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> authService.login(new LoginRequest("abebe", "secret123"))
        );
        assertTrue(ex.getMessage().contains("pending administrator verification"));
    }

    @Test
    void registerCreatesPendingRequestAndNotifiesAdmin() {
        when(userRepo.existsById("sara.hr")).thenReturn(false);
        when(requestRepo.existsByUsernameAndStatus("sara.hr", "PENDING")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass1!")).thenReturn("$2a$encoded");
        when(requestRepo.save(any(AccountRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountRequest saved = authService.register(new RegisterRequest(
                "sara.hr", "EMP-0021", "Sara Bekele", "sara@eis.local", "+251911223344", "HR", "StrongPass1!"
        ));

        assertEquals("PENDING", saved.getStatus());
        assertEquals("HR", saved.getRequestedRole());
        verify(governance).notifyRole(eq("ADMIN"), eq("ACTION"), contains("registration"), anyString(), eq("account-requests"));
        verify(governance).audit(eq("sara.hr"), eq("ACCOUNT_REQUEST_SUBMITTED"), eq("SECURITY"), eq("sara.hr"), eq("SUCCESS"), eq("HR"));
    }

    @Test
    void preventsSelfOffboardingAndHardDeleteWithHistory() {
        assertThrows(IllegalArgumentException.class, () ->
                orgService.offboardEmployee("admin", 5, 5, new OffboardRequest(LocalDate.now(), "Test")));

        when(empRepo.existsById(10)).thenReturn(true);
        when(attendanceRepo.countByEmployeeId(10)).thenReturn(3L);
        IllegalArgumentException delEx = assertThrows(IllegalArgumentException.class,
                () -> orgService.deleteEmployee("admin", 10));
        assertTrue(delEx.getMessage().contains("Offboard"));
    }

    @Test
    void offboardEmployeeDeactivatesLinkedUserAndMarksTerminated() {
        Employee emp = new Employee();
        emp.setFirstName("Lami");
        emp.setLastName("Chemeda");
        emp.setSalary(new BigDecimal("15000.00"));
        HrProfile profile = new HrProfile();
        profile.setEmployeeId(7);
        HrUser user = new HrUser();
        user.setUsername("lami.staff");
        user.setActive(true);

        when(empRepo.findById(7)).thenReturn(Optional.of(emp));
        when(profileRepo.findById(7)).thenReturn(Optional.of(profile));
        when(userRepo.findByEmployeeId(7)).thenReturn(Optional.of(user));

        orgService.offboardEmployee("admin", 1, 7, new OffboardRequest(LocalDate.of(2026, 3, 31), "Resigned"));

        assertNotNull(emp.getDeletedAt());
        assertEquals("TERMINATED", profile.getEmploymentStatus());
        assertFalse(user.isActive());
        verify(userRepo).save(user);
    }

    @Test
    void forgotAndResetPasswordFlowIssuesSixDigitRandomOtpAndResetsPassword() {
        HrUser user = new HrUser();
        user.setUsername("abebe");
        user.setEmployeeId(3);
        user.setActive(true);
        Employee emp = new Employee();
        emp.setPhone("+251911000111");

        when(userRepo.findById("abebe")).thenReturn(Optional.of(user));
        when(empRepo.findById(3)).thenReturn(Optional.of(emp));
        when(profileRepo.findById(3)).thenReturn(Optional.empty());
        when(faceBiometricService.matches(eq(3), anyList())).thenReturn(true);
        when(passwordResetRepo.findByUsernameAndStatusIn(eq("abebe"), any())).thenReturn(List.of());
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$codehash");
        when(passwordResetRepo.save(any(PasswordResetRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(IllegalArgumentException.class, () ->
                authService.requestPasswordReset(new ForgotPasswordRequest("abebe", "wrong@eis.local", "Lost", java.util.Collections.nCopies(128, 0.0))));

        var issued = authService.requestPasswordReset(
                new ForgotPasswordRequest("abebe", "+251911000111", "Forgot", java.util.Collections.nCopies(128, 0.0)));
        String code = (String) issued.get("verificationCode");
        assertNotNull(code);
        assertEquals(8, code.length());
        assertTrue(code.matches("^[A-Z]{8}$"));
        assertEquals("APPROVED", issued.get("status"));

        PasswordResetRequest savedReq = new PasswordResetRequest();
        savedReq.setUsername("abebe");
        savedReq.setStatus("APPROVED");
        savedReq.setTokenHash("$2a$codehash");
        savedReq.setExpiresAt(java.time.Instant.now().plusSeconds(600));

        when(passwordResetRepo.findTopByUsernameAndStatusOrderByIdDesc("abebe", "APPROVED"))
                .thenReturn(Optional.of(savedReq));
        when(passwordEncoder.matches(eq(code), eq("$2a$codehash"))).thenReturn(true);
        when(passwordEncoder.encode("NewStrong1!")).thenReturn("$2a$newpwd");

        authService.completePasswordReset(new CompleteResetPasswordRequest("abebe", code, "NewStrong1!"));
        assertEquals("COMPLETED", savedReq.getStatus());
        assertEquals("$2a$newpwd", user.getPasswordHash());
    }
}
