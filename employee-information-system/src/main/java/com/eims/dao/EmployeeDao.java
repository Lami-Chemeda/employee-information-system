package com.eims.dao;

import com.eims.config.ConnectionPool;
import com.eims.model.CoreModels.EmployeeChoice;
import com.eims.model.CoreModels.EmployeeInput;
import com.eims.model.CoreModels.ProfileInput;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Data access for employees, HR profiles, offboarding, dependency-safe deletion, and salary history.
 */
public final class EmployeeDao {
    public TableData listEmployees(Session session, boolean includeTerminated) throws SQLException {
        String filter = includeTerminated ? "" : "WHERE e.deleted_at IS NULL ";
        return JdbcHelper.read(session,
                "SELECT e.id AS ID, COALESCE(e.employee_code, CONCAT('EMP-', LPAD(e.id, 4, '0'))) AS Code, "
                        + "e.firstname AS FirstName, e.lastname AS LastName, e.city AS City, e.address AS Address, "
                        + "e.phone AS Phone, e.salary AS Salary, e.date_of_birth AS DOB, e.age AS Age, e.sex AS Sex, "
                        + "e.contract_type AS Contract, "
                        + "COALESCE(p.job_title, '') AS JobTitle, "
                        + "COALESCE(d.name, p.department, '') AS Department, "
                        + "p.hire_date AS HireDate, p.probation_end_date AS ProbationEnd, "
                        + "COALESCE(p.employment_status, 'ACTIVE') AS Status, "
                        + "COALESCE(p.email, '') AS Email, "
                        + "p.manager_id AS ManagerID, "
                        + "CASE WHEN m.id IS NULL THEN '' ELSE CONCAT(m.firstname, ' ', m.lastname) END AS Manager, "
                        + "e.emergency_contact_name AS EmergencyName, "
                        + "e.emergency_contact_phone AS EmergencyPhone, "
                        + "e.photo_path AS PhotoPath "
                        + "FROM employeeinfo.employee e "
                        + "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = e.id "
                        + "LEFT JOIN employeeinfo.department d ON d.id = p.department_id "
                        + "LEFT JOIN employeeinfo.employee m ON m.id = p.manager_id "
                        + filter
                        + "ORDER BY e.id");
    }

    public TableData myProfile(Session session, int employeeId) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT e.id AS ID, COALESCE(e.employee_code, CONCAT('EMP-', LPAD(e.id, 4, '0'))) AS Code, "
                        + "e.firstname AS FirstName, e.lastname AS LastName, e.city AS City, e.address AS Address, "
                        + "e.phone AS Phone, e.date_of_birth AS DOB, e.age AS Age, e.sex AS Sex, "
                        + "e.contract_type AS Contract, COALESCE(p.job_title, '') AS JobTitle, "
                        + "COALESCE(d.name, p.department, '') AS Department, p.hire_date AS HireDate, "
                        + "p.probation_end_date AS ProbationEnd, COALESCE(p.employment_status, 'ACTIVE') AS Status, "
                        + "COALESCE(p.email, '') AS Email, p.manager_id AS ManagerID, "
                        + "CASE WHEN m.id IS NULL THEN '' ELSE CONCAT(m.firstname, ' ', m.lastname) END AS Manager, "
                        + "e.emergency_contact_name AS EmergencyName, "
                        + "e.emergency_contact_phone AS EmergencyPhone, "
                        + "e.photo_path AS PhotoPath "
                        + "FROM employeeinfo.employee e "
                        + "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = e.id "
                        + "LEFT JOIN employeeinfo.department d ON d.id = p.department_id "
                        + "LEFT JOIN employeeinfo.employee m ON m.id = p.manager_id "
                        + "WHERE e.id = ?",
                employeeId);
    }

    public TableData employeeAccountSummary(Session session, int employeeId) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT username AS Username, role AS Role, active AS Active, "
                        + "must_change_password AS PasswordResetRequired "
                        + "FROM employeeinfo.hr_user WHERE employee_id = ?",
                employeeId);
    }

    public List<EmployeeChoice> listChoices(Session session, boolean onlyManagers) throws SQLException {
        String sql = onlyManagers
                ? "SELECT e.id, COALESCE(e.employee_code, CONCAT('EMP-', LPAD(e.id, 4, '0'))), "
                        + "CONCAT(e.firstname, ' ', e.lastname), COALESCE(d.name, p.department, '') "
                        + "FROM employeeinfo.employee e "
                        + "JOIN employeeinfo.hr_user u ON u.employee_id = e.id AND u.role = 'MANAGER' AND u.active = TRUE "
                        + "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = e.id "
                        + "LEFT JOIN employeeinfo.department d ON d.id = p.department_id "
                        + "WHERE e.deleted_at IS NULL ORDER BY e.firstname, e.lastname"
                : "SELECT e.id, COALESCE(e.employee_code, CONCAT('EMP-', LPAD(e.id, 4, '0'))), "
                        + "CONCAT(e.firstname, ' ', e.lastname), COALESCE(d.name, p.department, '') "
                        + "FROM employeeinfo.employee e "
                        + "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = e.id "
                        + "LEFT JOIN employeeinfo.department d ON d.id = p.department_id "
                        + "WHERE e.deleted_at IS NULL ORDER BY e.id";
        List<EmployeeChoice> choices = new ArrayList<>();
        try (Connection connection = ConnectionPool.borrow()) {
            JdbcHelper.ensureActive(connection, session, false, false);
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    choices.add(new EmployeeChoice(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4)));
                }
            }
        }
        return choices;
    }

    public int saveEmployee(Session session, EmployeeInput input) {
        return JdbcHelper.inTransaction(session, connection -> {
            BigDecimal previousSalary = null;
            if (input.id() != null) {
                try (PreparedStatement prevStmt = connection.prepareStatement(
                        "SELECT salary FROM employeeinfo.employee WHERE id = ? FOR UPDATE")) {
                    prevStmt.setInt(1, input.id());
                    try (ResultSet rs = prevStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Employee not found.");
                        }
                        previousSalary = rs.getBigDecimal(1);
                    }
                }
            }

            String sql = input.id() == null
                    ? "INSERT INTO employeeinfo.employee (employee_code, firstname, lastname, city, address, phone, "
                            + "salary, age, date_of_birth, sex, contract_type, emergency_contact_name, emergency_contact_phone, photo_path) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
                    : "UPDATE employeeinfo.employee SET employee_code = ?, firstname = ?, lastname = ?, city = ?, "
                            + "address = ?, phone = ?, salary = ?, age = ?, date_of_birth = ?, sex = ?, "
                            + "contract_type = ?, emergency_contact_name = ?, emergency_contact_phone = ?, photo_path = ? WHERE id = ?";

            int targetId;
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                String providedCode = (input.employeeCode() == null || input.employeeCode().isBlank())
                        ? null : input.employeeCode().trim().toUpperCase(java.util.Locale.ROOT);
                if (providedCode == null) {
                    statement.setNull(1, Types.VARCHAR);
                } else {
                    statement.setString(1, providedCode);
                }
                statement.setString(2, input.firstName());
                statement.setString(3, input.lastName());
                statement.setString(4, input.city());
                statement.setString(5, input.address());
                statement.setString(6, input.phone());
                statement.setBigDecimal(7, input.salary());
                statement.setInt(8, input.age());
                if (input.dateOfBirth() == null) {
                    statement.setNull(9, Types.DATE);
                } else {
                    statement.setDate(9, Date.valueOf(input.dateOfBirth()));
                }
                statement.setString(10, input.sex());
                statement.setString(11, input.contractType());
                statement.setString(12, input.emergencyContactName());
                statement.setString(13, input.emergencyContactPhone());
                statement.setString(14, input.photoPath() == null ? "" : input.photoPath());
                if (input.id() != null) {
                    statement.setInt(15, input.id());
                }
                statement.executeUpdate();
                if (input.id() == null) {
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("No employee ID was generated.");
                        }
                        targetId = keys.getInt(1);
                    }
                    if (providedCode == null) {
                        try (PreparedStatement codeStmt = connection.prepareStatement(
                                "UPDATE employeeinfo.employee SET employee_code = ? WHERE id = ?")) {
                            codeStmt.setString(1, String.format("EMP-%04d", targetId));
                            codeStmt.setInt(2, targetId);
                            codeStmt.executeUpdate();
                        }
                    }
                } else {
                    targetId = input.id();
                }
            }

            if (previousSalary != null && previousSalary.compareTo(input.salary()) != 0) {
                insertSalaryHistory(connection, targetId, previousSalary, input.salary(),
                        LocalDate.now(), "Employee record salary update", session.username());
            }
            String detail = previousSalary != null && previousSalary.compareTo(input.salary()) != 0
                    ? "salary " + previousSalary + " -> " + input.salary()
                    : input.firstName() + " " + input.lastName();
            JdbcHelper.audit(connection, session.username(),
                    input.id() == null ? "EMPLOYEE_CREATED" : "EMPLOYEE_UPDATED", "EMPLOYEES",
                    "employee:" + targetId, "SUCCESS", detail);
            return targetId;
        });
    }

    public void reviseSalary(Session session, int employeeId, BigDecimal newSalary, LocalDate effectiveDate, String reason) {
        JdbcHelper.inTransaction(session, connection -> {
            BigDecimal currentSalary;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT salary FROM employeeinfo.employee WHERE id = ? AND deleted_at IS NULL FOR UPDATE")) {
                lookup.setInt(1, employeeId);
                try (ResultSet rs = lookup.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Active employee not found.");
                    }
                    currentSalary = rs.getBigDecimal(1);
                }
            }
            if (currentSalary.compareTo(newSalary) == 0) {
                throw new IllegalArgumentException("New salary matches the current salary.");
            }
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE employeeinfo.employee SET salary = ? WHERE id = ?")) {
                update.setBigDecimal(1, newSalary);
                update.setInt(2, employeeId);
                update.executeUpdate();
            }
            insertSalaryHistory(connection, employeeId, currentSalary, newSalary, effectiveDate, reason, session.username());
            JdbcHelper.audit(connection, session.username(), "SALARY_REVISED", "PAYROLL",
                    "employee:" + employeeId, "SUCCESS",
                    currentSalary + " -> " + newSalary + " (" + reason + ")");
            JdbcHelper.notifyEmployee(connection, employeeId, "INFO", "Compensation updated",
                    "Your base salary was updated effective " + effectiveDate + ".", "My Profile");
            return null;
        });
    }

    public TableData listSalaryHistory(Session session, Integer employeeId) throws SQLException {
        if (employeeId == null) {
            return JdbcHelper.read(session,
                    "SELECT sh.id AS ID, e.id AS EmployeeID, "
                            + "CONCAT(e.firstname, ' ', e.lastname) AS Employee, "
                            + "sh.previous_salary AS PreviousSalary, sh.new_salary AS NewSalary, "
                            + "sh.effective_date AS EffectiveDate, sh.reason AS Reason, "
                            + "sh.approved_by AS ApprovedBy, sh.created_at AS RecordedAt "
                            + "FROM employeeinfo.salary_history sh "
                            + "JOIN employeeinfo.employee e ON e.id = sh.employee_id "
                            + "ORDER BY sh.id DESC LIMIT 500");
        }
        return JdbcHelper.read(session,
                "SELECT sh.id AS ID, sh.previous_salary AS PreviousSalary, sh.new_salary AS NewSalary, "
                        + "sh.effective_date AS EffectiveDate, sh.reason AS Reason, "
                        + "sh.approved_by AS ApprovedBy, sh.created_at AS RecordedAt "
                        + "FROM employeeinfo.salary_history sh WHERE sh.employee_id = ? ORDER BY sh.id DESC",
                employeeId);
    }

    public void saveProfile(Session session, ProfileInput input) {
        JdbcHelper.inTransaction(session, connection -> {
            if (input.managerId() != null) {
                try (PreparedStatement check = connection.prepareStatement(
                        "SELECT COUNT(*) FROM employeeinfo.hr_user WHERE employee_id = ? AND role = 'MANAGER' AND active = TRUE")) {
                    check.setInt(1, input.managerId());
                    try (ResultSet result = check.executeQuery()) {
                        result.next();
                        if (result.getInt(1) != 1) {
                            throw new IllegalArgumentException("Manager must have an active MANAGER account.");
                        }
                    }
                }
            }
            String resolvedDeptName = input.departmentName() == null ? "" : input.departmentName();
            if (input.departmentId() != null) {
                try (PreparedStatement deptStmt = connection.prepareStatement(
                        "SELECT name FROM employeeinfo.department WHERE id = ?")) {
                    deptStmt.setInt(1, input.departmentId());
                    try (ResultSet rs = deptStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Selected department does not exist.");
                        }
                        resolvedDeptName = rs.getString(1);
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO employeeinfo.hr_profile "
                            + "(employee_id, job_title, department, department_id, hire_date, probation_end_date, "
                            + "employment_status, email, manager_id) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE job_title = VALUES(job_title), department = VALUES(department), "
                            + "department_id = VALUES(department_id), hire_date = VALUES(hire_date), "
                            + "probation_end_date = VALUES(probation_end_date), employment_status = VALUES(employment_status), "
                            + "email = VALUES(email), manager_id = VALUES(manager_id)")) {
                statement.setInt(1, input.employeeId());
                statement.setString(2, input.jobTitle());
                statement.setString(3, resolvedDeptName);
                if (input.departmentId() == null) {
                    statement.setNull(4, Types.INTEGER);
                } else {
                    statement.setInt(4, input.departmentId());
                }
                if (input.hireDate() == null) {
                    statement.setNull(5, Types.DATE);
                } else {
                    statement.setDate(5, Date.valueOf(input.hireDate()));
                }
                if (input.probationEndDate() == null) {
                    statement.setNull(6, Types.DATE);
                } else {
                    statement.setDate(6, Date.valueOf(input.probationEndDate()));
                }
                statement.setString(7, input.employmentStatus());
                statement.setString(8, input.email());
                if (input.managerId() == null) {
                    statement.setNull(9, Types.INTEGER);
                } else {
                    statement.setInt(9, input.managerId());
                }
                statement.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "PROFILE_UPDATED", "EMPLOYEES",
                    "employee:" + input.employeeId(), "SUCCESS",
                    input.jobTitle() + " / " + resolvedDeptName + " / " + input.employmentStatus());
            return null;
        });
    }

    public void offboardEmployee(Session session, int employeeId, LocalDate terminationDate, String reason) {
        JdbcHelper.inTransaction(session, connection -> {
            if (session.employeeId() != null && session.employeeId() == employeeId) {
                throw new IllegalArgumentException("You cannot offboard your own account.");
            }
            try (PreparedStatement emp = connection.prepareStatement(
                    "UPDATE employeeinfo.employee SET deleted_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted_at IS NULL")) {
                emp.setInt(1, employeeId);
                if (emp.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Active employee not found or already offboarded.");
                }
            }
            try (PreparedStatement prof = connection.prepareStatement(
                    "INSERT INTO employeeinfo.hr_profile (employee_id, employment_status, termination_date, termination_reason) "
                            + "VALUES (?, 'TERMINATED', ?, ?) "
                            + "ON DUPLICATE KEY UPDATE employment_status = 'TERMINATED', "
                            + "termination_date = VALUES(termination_date), termination_reason = VALUES(termination_reason)")) {
                prof.setInt(1, employeeId);
                prof.setDate(2, Date.valueOf(terminationDate));
                prof.setString(3, reason);
                prof.executeUpdate();
            }
            try (PreparedStatement user = connection.prepareStatement(
                    "UPDATE employeeinfo.hr_user SET active = FALSE WHERE employee_id = ?")) {
                user.setInt(1, employeeId);
                user.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "EMPLOYEE_OFFBOARDED", "EMPLOYEES",
                    "employee:" + employeeId, "SUCCESS", terminationDate + ": " + reason);
            return null;
        });
    }

    public void deleteEmployee(Session session, int employeeId) {
        JdbcHelper.inTransaction(session, connection -> {
            if (hasDependencies(connection, employeeId)) {
                throw new IllegalArgumentException(
                        "Cannot permanently delete employee #" + employeeId
                                + " because attendance, leave, payroll, salary, review, document, or account records exist. Use Offboard instead.");
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM employeeinfo.employee WHERE id = ?")) {
                statement.setInt(1, employeeId);
                if (statement.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Employee not found.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "EMPLOYEE_DELETED", "EMPLOYEES",
                    "employee:" + employeeId, "SUCCESS", "Hard delete");
            return null;
        });
    }

    private static boolean hasDependencies(Connection connection, int employeeId) throws SQLException {
        String[] queries = {
                "SELECT 1 FROM employeeinfo.attendance WHERE employee_id = ? LIMIT 1",
                "SELECT 1 FROM employeeinfo.leave_request WHERE employee_id = ? OR manager_id = ? LIMIT 1",
                "SELECT 1 FROM employeeinfo.payroll_entry WHERE employee_id = ? LIMIT 1",
                "SELECT 1 FROM employeeinfo.salary_history WHERE employee_id = ? LIMIT 1",
                "SELECT 1 FROM employeeinfo.performance_review WHERE employee_id = ? LIMIT 1",
                "SELECT 1 FROM employeeinfo.employee_document WHERE employee_id = ? LIMIT 1",
                "SELECT 1 FROM employeeinfo.hr_user WHERE employee_id = ? LIMIT 1"
        };
        for (String sql : queries) {
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                stmt.setInt(1, employeeId);
                if (sql.contains("OR manager_id")) {
                    stmt.setInt(2, employeeId);
                }
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void insertSalaryHistory(Connection connection, int employeeId, BigDecimal previousSalary,
                                            BigDecimal newSalary, LocalDate effectiveDate, String reason,
                                            String approvedBy) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "INSERT INTO employeeinfo.salary_history "
                        + "(employee_id, previous_salary, new_salary, effective_date, reason, approved_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?)")) {
            stmt.setInt(1, employeeId);
            stmt.setBigDecimal(2, previousSalary);
            stmt.setBigDecimal(3, newSalary);
            stmt.setDate(4, Date.valueOf(effectiveDate));
            stmt.setString(5, reason);
            stmt.setString(6, approvedBy);
            stmt.executeUpdate();
        }
    }
}
