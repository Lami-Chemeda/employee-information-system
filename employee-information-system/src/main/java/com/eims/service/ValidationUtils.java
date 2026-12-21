package com.eims.service;

import com.eims.model.CoreModels.EmployeeInput;
import com.eims.model.CoreModels.ProfileInput;
import com.eims.model.CoreModels.Session;
import com.eims.model.Enums.ContractType;
import com.eims.model.Enums.DocumentType;
import com.eims.model.Enums.EmploymentStatus;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.DocumentInput;
import com.eims.model.HrModels.ReviewInput;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Centralized domain validation, flexible date parsing, and authorization checks.
 */
public final class ValidationUtils {
    private static final Pattern PHONE_PATTERN = Pattern.compile("\\+?[0-9]{7,19}");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{3,23}$");
    private static final BigDecimal MAX_SALARY = new BigDecimal("9999999999.99");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("d-M-yyyy"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd")
    );
    private static final List<DateTimeFormatter> DATETIME_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    );

    private ValidationUtils() {
    }

    public static void requireRole(Session session, Role... allowed) {
        if (session == null || !session.hasRole(allowed)) {
            throw new IllegalArgumentException("You do not have permission for this action.");
        }
    }

    public static int requireLinkedEmployee(Session session) {
        if (session == null || session.employeeId() == null) {
            throw new IllegalArgumentException("Your account is not linked to an employee record.");
        }
        return session.employeeId();
    }

    public static int resolveAge(LocalDate dob, int fallbackAge) {
        if (dob != null) {
            int computed = Period.between(dob, LocalDate.now()).getYears();
            if (computed < 16 || computed > 120) {
                throw new IllegalArgumentException("Date of birth must correspond to age between 16 and 120.");
            }
            return computed;
        }
        if (fallbackAge < 16 || fallbackAge > 120) {
            throw new IllegalArgumentException("Age must be between 16 and 120.");
        }
        return fallbackAge;
    }

    public static void validateEmployee(EmployeeInput input) {
        if (isBlank(input.firstName()) || input.firstName().length() > 34) {
            throw new IllegalArgumentException("First name is required (max 34 characters).");
        }
        if (isBlank(input.lastName()) || input.lastName().length() > 34) {
            throw new IllegalArgumentException("Last name is required (max 34 characters).");
        }
        if (isBlank(input.city()) || input.city().length() > 80) {
            throw new IllegalArgumentException("City is required (max 80 characters).");
        }
        if (input.address() != null && input.address().length() > 200) {
            throw new IllegalArgumentException("Address cannot exceed 200 characters.");
        }
        if (input.phone() == null || !PHONE_PATTERN.matcher(input.phone()).matches()) {
            throw new IllegalArgumentException("Phone must contain 7 to 19 digits (optional leading '+').");
        }
        validateSalary(input.salary());
        resolveAge(input.dateOfBirth(), input.age());
        if (!Set.of("M", "F").contains(input.sex())) {
            throw new IllegalArgumentException("Sex must be M or F.");
        }
        ContractType.parse(input.contractType());
        if (input.employeeCode() != null && input.employeeCode().length() > 24) {
            throw new IllegalArgumentException("Employee code cannot exceed 24 characters.");
        }
        if (input.emergencyContactPhone() != null && !input.emergencyContactPhone().isBlank()
                && !PHONE_PATTERN.matcher(input.emergencyContactPhone()).matches()) {
            throw new IllegalArgumentException("Emergency phone must contain 7 to 19 digits.");
        }
    }

    public static void validateSalary(BigDecimal salary) {
        if (salary == null || salary.signum() < 0 || salary.scale() > 2 || salary.compareTo(MAX_SALARY) > 0) {
            throw new IllegalArgumentException("Salary must be non-negative with at most 2 decimal places.");
        }
    }

    public static void validateProfile(ProfileInput input) {
        if (input.jobTitle().length() > 100 || input.departmentName().length() > 100) {
            throw new IllegalArgumentException("Job title and department cannot exceed 100 characters.");
        }
        if (input.email() != null && !input.email().isBlank()) {
            if (input.email().length() > 254 || !EMAIL_PATTERN.matcher(input.email()).matches()) {
                throw new IllegalArgumentException("Enter a valid email address.");
            }
        }
        EmploymentStatus.parse(input.employmentStatus());
        if (input.managerId() != null && input.managerId() == input.employeeId()) {
            throw new IllegalArgumentException("An employee cannot be their own manager.");
        }
        if (input.hireDate() != null && input.probationEndDate() != null
                && input.probationEndDate().isBefore(input.hireDate())) {
            throw new IllegalArgumentException("Probation end date cannot be before hire date.");
        }
    }

    public static void validateDepartment(String code, String name, BigDecimal budget) {
        if (isBlank(code) || code.length() > 20) {
            throw new IllegalArgumentException("Department code is required (max 20 characters).");
        }
        if (isBlank(name) || name.length() > 100) {
            throw new IllegalArgumentException("Department name is required (max 100 characters).");
        }
        if (budget == null || budget.signum() < 0 || budget.scale() > 2) {
            throw new IllegalArgumentException("Department budget must be non-negative (max 2 decimals).");
        }
    }

    public static void validateReview(ReviewInput input) {
        if (isBlank(input.reviewPeriod()) || input.reviewPeriod().length() > 32) {
            throw new IllegalArgumentException("Review period is required (e.g. 2026-Q4).");
        }
        int[] scores = {
                input.qualityScore(), input.productivityScore(), input.teamworkScore(),
                input.communicationScore(), input.punctualityScore()
        };
        for (int s : scores) {
            if (s < 1 || s > 5) {
                throw new IllegalArgumentException("All criteria ratings must be between 1 and 5.");
            }
        }
        if (input.reviewedAt() == null) {
            throw new IllegalArgumentException("Review date is required.");
        }
    }

    public static void validateDocument(DocumentInput input) {
        DocumentType.parse(input.docType());
        if (isBlank(input.title()) || input.title().length() > 140) {
            throw new IllegalArgumentException("Document title is required (max 140 characters).");
        }
        if (input.issueDate() != null && input.expiryDate() != null
                && input.expiryDate().isBefore(input.issueDate())) {
            throw new IllegalArgumentException("Document expiry date cannot be before issue date.");
        }
    }

    public static void validateRegistration(String username, String fullName, String email,
                                            String phone, char[] password, char[] confirmation) {
        if (username == null || !USERNAME_PATTERN.matcher(username.trim()).matches()) {
            throw new IllegalArgumentException(
                    "Username must be 3 to 23 characters using letters, numbers, '.', '_' or '-'.");
        }
        if (isBlank(fullName) || fullName.trim().length() > 80) {
            throw new IllegalArgumentException("Full name is required (max 80 characters).");
        }
        if (isBlank(email) || email.trim().length() > 254 || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (phone == null || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new IllegalArgumentException("Phone must contain 7 to 19 digits (optional leading '+').");
        }
        if (password == null || password.length < 8 || password.length > 255) {
            throw new IllegalArgumentException("Password must contain 8 to 255 characters.");
        }
        if (!java.util.Arrays.equals(password, confirmation)) {
            throw new IllegalArgumentException("Password and confirmation do not match.");
        }
    }

    public static String sanitizeCsvCell(Object value) {
        String text = value == null ? "" : value.toString();
        String trimmed = text.stripLeading();
        if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    public static LocalDate parseFlexibleDate(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (DateTimeFormatter fmt : DATE_FORMATS) {
            try {
                return LocalDate.parse(trimmed, fmt);
            } catch (DateTimeParseException ignored) {
                // Try next accepted date format.
            }
        }
        throw new IllegalArgumentException(
                "Invalid " + fieldName + " '" + trimmed + "'. Use YYYY-MM-DD (e.g. 1994-02-01) or DD/MM/YYYY (e.g. 01/02/1994).");
    }

    public static LocalDate requireFlexibleDate(String raw, String fieldName) {
        LocalDate parsed = parseFlexibleDate(raw, fieldName);
        if (parsed == null) {
            throw new IllegalArgumentException(fieldName + " is required (e.g. 2026-12-21 or 21/12/2026).");
        }
        return parsed;
    }

    public static LocalDateTime parseFlexibleDateTime(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (DateTimeFormatter fmt : DATETIME_FORMATS) {
            try {
                return LocalDateTime.parse(trimmed, fmt);
            } catch (DateTimeParseException ignored) {
                // Try next accepted datetime format.
            }
        }
        throw new IllegalArgumentException(
                "Invalid " + fieldName + " '" + trimmed + "'. Use YYYY-MM-DD HH:MM or YYYY-MM-DDTHH:MM.");
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
