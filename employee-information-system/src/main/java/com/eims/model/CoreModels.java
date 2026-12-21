package com.eims.model;

import com.eims.model.Enums.Role;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Core session, table, employee, department, and role-specific dashboard data models.
 */
public final class CoreModels {
    private CoreModels() {
    }

    public record Session(String username, Role role, Integer employeeId, boolean mustChangePassword) {
        public boolean hasRole(Role... allowed) {
            return role.isOneOf(allowed);
        }

        public boolean hasRoleName(String... allowed) {
            for (String candidate : allowed) {
                if (role.name().equals(candidate)) {
                    return true;
                }
            }
            return false;
        }
    }

    public record TableData(String[] columns, List<Object[]> rows) {
    }

    public record EmployeeChoice(int id, String employeeCode, String fullName, String department) {
        @Override
        public String toString() {
            String code = (employeeCode == null || employeeCode.isBlank()) ? "#" + id : employeeCode;
            String dept = (department == null || department.isBlank()) ? "" : " · " + department;
            return code + " - " + fullName + dept;
        }
    }

    public record DepartmentChoice(int id, String code, String name) {
        @Override
        public String toString() {
            return code + " - " + name;
        }
    }

    public record EmployeeInput(
            Integer id,
            String employeeCode,
            String firstName,
            String lastName,
            String city,
            String address,
            String phone,
            BigDecimal salary,
            LocalDate dateOfBirth,
            int age,
            String sex,
            String contractType,
            String emergencyContactName,
            String emergencyContactPhone,
            String photoPath
    ) {
        public EmployeeInput(
                Integer id, String employeeCode, String firstName, String lastName, String city,
                String address, String phone, BigDecimal salary, LocalDate dateOfBirth, int age,
                String sex, String contractType, String emergencyContactName, String emergencyContactPhone) {
            this(id, employeeCode, firstName, lastName, city, address, phone, salary,
                    dateOfBirth, age, sex, contractType, emergencyContactName, emergencyContactPhone, "");
        }
    }

    public record ProfileInput(
            int employeeId,
            String jobTitle,
            Integer departmentId,
            String departmentName,
            LocalDate hireDate,
            LocalDate probationEndDate,
            String employmentStatus,
            String email,
            Integer managerId
    ) {
    }

    public record NotificationItem(String severity, String title, String detail) {
    }

    public record DashboardMetrics(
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
            Map<String, Integer> departmentHeadcount,
            List<NotificationItem> notifications
    ) {
    }
}
