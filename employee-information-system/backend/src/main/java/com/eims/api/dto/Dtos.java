package com.eims.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class Dtos {
    private Dtos() {}

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
    public record AuthResponse(String token, String username, String role, Integer employeeId, boolean mustChangePassword) {}

    public record RegisterRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,23}$") String username,
            @Size(max = 24) String employeeCode,
            @NotBlank @Size(max = 80) String fullName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "\\+?[0-9]{7,19}") String phone,
            @NotBlank String requestedRole,
            @NotBlank @Size(min = 8, max = 255) String password
    ) {}

    public record ApproveAccountRequest(Integer employeeId, @NotBlank String assignedRole, String note) {}
    public record RejectAccountRequest(@NotBlank String note) {}
    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 8, max = 255) String newPassword) {}
    public record ForgotPasswordRequest(
            @NotBlank @Size(max = 23) String username,
            @NotBlank @Size(max = 254) String contactInfo,
            @Size(max = 255) String reason,
            @NotNull @Size(min = 128, max = 128) List<Double> faceDescriptor
    ) {}
    public record CompleteResetPasswordRequest(
            @NotBlank @Size(max = 23) String username,
            @NotBlank @Size(min = 6, max = 32) String resetCode,
            @NotBlank @Size(min = 8, max = 255) String newPassword
    ) {}
    public record UpsertUserRequest(@NotBlank @Size(max = 23) String username, @NotBlank String role,
                                    Integer employeeId, @NotBlank @Size(min = 8, max = 255) String temporaryPassword,
                                    boolean active) {}

    public record EmployeeRequest(
            String employeeCode,
            @NotBlank @Size(max = 34) String firstName,
            @NotBlank @Size(max = 34) String lastName,
            @NotBlank @Size(max = 80) String city,
            @Size(max = 200) String address,
            @NotBlank @Pattern(regexp = "\\+?[0-9]{7,19}") String phone,
            @NotNull @DecimalMin("0.00") BigDecimal salary,
            LocalDate dateOfBirth,
            Integer age,
            @NotBlank @Pattern(regexp = "^[MF]$") String sex,
            @NotBlank String contractType,
            @Size(max = 100) String emergencyContactName,
            @Size(max = 20) String emergencyContactPhone,
            @Size(max = 500) String photoPath,
            @Email @Size(max = 254) String email,
            @Pattern(regexp = "^(?:[A-Za-z0-9._-]{3,23})?$") String loginUsername,
            @Size(min = 8, max = 255) String temporaryPassword,
            boolean faceConsentGiven,
            @Size(min = 128, max = 128) List<Double> faceDescriptor
    ) {}

    public record ProfileRequest(
            @Size(max = 100) String jobTitle,
            Integer departmentId,
            @Size(max = 100) String departmentName,
            LocalDate hireDate,
            LocalDate probationEndDate,
            @NotBlank String employmentStatus,
            String email,
            Integer managerId,
            @Size(max = 64) String bankAccount,
            @Size(max = 32) String tinNumber
    ) {}

    public record OnboardingTaskRequest(
            @NotBlank @Size(max = 140) String title,
            @NotBlank @Size(max = 32) String category,
            LocalDate dueDate
    ) {}

    public record SalaryRevisionRequest(@NotNull @DecimalMin("0.00") BigDecimal newSalary,
                                        @NotNull LocalDate effectiveDate,
                                        @NotBlank @Size(max = 255) String reason) {}

    public record OffboardRequest(@NotNull LocalDate terminationDate, @NotBlank @Size(max = 255) String reason) {}

    public record EmployeeView(
            Integer id, String employeeCode, String firstName, String lastName, String fullName,
            String city, String address, String phone, BigDecimal salary, LocalDate dateOfBirth,
            int age, String sex, String contractType, String emergencyContactName,
            String emergencyContactPhone, String photoPath, boolean deleted,
            String jobTitle, Integer departmentId, String departmentName,
            LocalDate hireDate, LocalDate probationEndDate, String employmentStatus,
            String email, Integer managerId, String managerName,
            String bankAccount, String tinNumber
    ) {}

    public record DepartmentRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 300) String description,
            @Size(max = 100) String location,
            @NotNull @DecimalMin("0.00") BigDecimal budget,
            Integer headEmployeeId,
            boolean active
    ) {}

    public record DepartmentView(
            Integer id, String code, String name, String description, String location,
            BigDecimal budget, Integer headEmployeeId, String headEmployeeName,
            long activeEmployees, BigDecimal monthlySalaryTotal, boolean active
    ) {}

    public record LeaveRequestDto(
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            @NotBlank String leaveType,
            @NotBlank @Size(max = 500) String reason,
            String attachmentPath
    ) {}

    public record LeaveDecisionDto(boolean approve, String note) {}
    public record LeavePolicyDto(@NotBlank String code, @NotBlank String displayName,
                                 @Min(0) @Max(365) int annualQuota, @Min(0) @Max(365) int carryForwardMax,
                                 boolean paid, boolean requiresDocument, boolean active) {}
    public record LeaveBalanceView(String code, String displayName, int annualQuota, int adjustments,
                                   int usedDays, int pendingDays, int remainingDays) {}
    public record AdjustBalanceDto(@NotNull Integer employeeId, @NotBlank String leaveType,
                                   int year, int deltaDays, @NotBlank String txType, @NotBlank String note) {}
    public record HolidayDto(@NotNull LocalDate holidayDate, @NotBlank String name) {}

    public record ShiftDto(@NotBlank String name, @NotBlank String startTime, @NotBlank String endTime,
                           @Min(0) @Max(120) int graceMinutes, @Min(0) @Max(240) int breakMinutes,
                           @Min(60) @Max(960) int standardMinutes, boolean overnight) {}
    public record AttendanceCorrectionDto(@NotNull LocalDateTime checkIn, LocalDateTime checkOut,
                                          @NotBlank String notes) {}

    public record PayrollGenerateDto(@Min(2000) @Max(2100) int year, @Min(1) @Max(12) int month) {}
    public record PayrollEntryUpdateDto(@NotNull @DecimalMin("0.00") BigDecimal allowances,
                                        @NotNull @DecimalMin("0.00") BigDecimal bonuses,
                                        @NotNull @DecimalMin("0.00") BigDecimal otherDeductions,
                                        String notes) {}

    public record ReviewDto(
            @NotNull Integer employeeId,
            @NotBlank @Size(max = 32) String reviewPeriod,
            @Min(1) @Max(5) int qualityScore,
            @Min(1) @Max(5) int productivityScore,
            @Min(1) @Max(5) int teamworkScore,
            @Min(1) @Max(5) int communicationScore,
            @Min(1) @Max(5) int punctualityScore,
            String goalsSummary,
            String strengths,
            String improvements,
            @NotNull LocalDate reviewedAt
    ) {}

    public record DocumentDto(
            @NotNull Integer employeeId,
            @NotBlank String docType,
            @NotBlank @Size(max = 140) String title,
            String filePath,
            LocalDate issueDate,
            LocalDate expiryDate,
            String notes
    ) {}

    public record AnnouncementDto(@NotBlank String title, @NotBlank String body,
                                  @NotBlank String audienceRole, @NotNull LocalDate publishDate,
                                  LocalDate expiryDate) {}
    public record SettingDto(@NotBlank String settingValue, String description) {}
    public record TaxBracketDto(@NotNull @DecimalMin("0.00") BigDecimal minIncome,
                                BigDecimal maxIncome,
                                @NotNull @DecimalMin("0.00") BigDecimal ratePercent,
                                @NotNull @DecimalMin("0.00") BigDecimal deductionAmount,
                                boolean active) {}

    public record NotificationAlert(String severity, String title, String detail) {}
    public record ChartPoint(String name, int value) {}

    public record DashboardResponse(
            String scopeLabel,
            int totalEmployees,
            int activeEmployees,
            int onLeaveTodayCount,
            int departmentsCount,
            int pendingLeaveCount,
            int checkedInTodayCount,
            BigDecimal monthlyPayrollTotal,
            int expiringDocumentsCount,
            int unreadNotificationsCount,
            String currencySymbol,
            List<ChartPoint> chartData,
            List<NotificationAlert> alerts
    ) {}

    public record PayslipView(
            Long entryId, Integer runId, int year, int month, String runStatus,
            String organizationName, String currencySymbol,
            Integer employeeId, String employeeCode, String employeeName, String jobTitle, String department,
            String bankAccount, String tinNumber,
            BigDecimal baseSalary, BigDecimal allowances, BigDecimal bonuses,
            BigDecimal overtimeHours, BigDecimal overtimePay,
            int unpaidLeaveDays, BigDecimal unpaidLeaveDeduction,
            BigDecimal grossPay, BigDecimal taxDeduction,
            BigDecimal employeePension, BigDecimal employerPension,
            BigDecimal otherDeductions, BigDecimal netPay, String notes
    ) {}
}
