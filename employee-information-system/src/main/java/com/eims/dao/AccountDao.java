package com.eims.dao;

import com.eims.config.ConnectionPool;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.security.AccountPasswords;
import com.eims.security.PasswordHasher;
import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Data access for authentication, password management, account provisioning, and self-registration approvals.
 */
public final class AccountDao {
    public Session authenticate(String username, char[] password) throws SQLException, GeneralSecurityException {
        try (Connection connection = ConnectionPool.borrow();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT l.password, u.role, u.employee_id, u.active, u.must_change_password "
                             + "FROM employees.login l "
                             + "JOIN employeeinfo.hr_user u ON u.username = l.username COLLATE utf8mb4_general_ci "
                             + "WHERE l.username = ?")) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalArgumentException(describeMissingAccount(connection, username));
                }
                String hash = result.getString(1);
                Role role = Role.parse(result.getString(2));
                int empId = result.getInt(3);
                Integer linkedEmployee = result.wasNull() ? null : empId;
                boolean active = result.getBoolean(4);
                boolean mustChange = result.getBoolean(5);
                if (result.next()) {
                    throw new IllegalArgumentException(
                            "Duplicate login records exist for '" + username
                                    + "'. Run bash database/setup-mysql.sh or clean duplicate rows in employees.login.");
                }
                if (!active || !PasswordHasher.verify(password, hash)) {
                    throw new IllegalArgumentException("Invalid credentials or account is inactive.");
                }
                if (role != Role.ADMIN && linkedEmployee == null) {
                    throw new IllegalArgumentException("This account needs a valid role and employee link.");
                }
                if (PasswordHasher.needsUpgrade(hash)) {
                    try (PreparedStatement upgrade = connection.prepareStatement(
                            "UPDATE employees.login SET password = ? WHERE username = ? AND BINARY password = BINARY ?")) {
                        upgrade.setString(1, PasswordHasher.hash(password));
                        upgrade.setString(2, username);
                        upgrade.setString(3, hash);
                        if (upgrade.executeUpdate() != 1) {
                            throw new IllegalArgumentException("Account changed during sign-in. Please try again.");
                        }
                    }
                }
                return new Session(username, role, linkedEmployee, mustChange);
            }
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 1146) {
                throw new SQLException(
                        "Database HR tables are not initialized yet (missing " + ex.getMessage() + ").\n"
                                + "Run: bash database/setup-mysql.sh",
                        ex.getSQLState(), ex.getErrorCode(), ex);
            }
            throw ex;
        }
    }

    private String describeMissingAccount(Connection connection, String username) {
        try (PreparedStatement reqStmt = connection.prepareStatement(
                "SELECT status, decision_note FROM employeeinfo.account_request "
                        + "WHERE username = ? ORDER BY id DESC LIMIT 1")) {
            reqStmt.setString(1, username);
            try (ResultSet rs = reqStmt.executeQuery()) {
                if (rs.next()) {
                    String status = rs.getString(1);
                    String note = rs.getString(2);
                    if ("PENDING".equals(status)) {
                        return "Your account is pending administrator verification and approval.";
                    }
                    if ("REJECTED".equals(status)) {
                        return (note == null || note.isBlank())
                                ? "Your account registration request was rejected by an administrator."
                                : "Your account registration request was rejected: " + note;
                    }
                }
            }
        } catch (SQLException ignored) {
            // Fall back to generic message if account_request table is not yet created.
        }
        return "Invalid credentials or account not approved by an administrator.";
    }

    public void submitRegistrationRequest(String username, String passwordHash, String employeeCode,
                                          String fullName, String email, String phone, Role requestedRole)
            throws SQLException {
        try (Connection connection = ConnectionPool.borrow()) {
            connection.setAutoCommit(false);
            try {
                if (existsIn(connection, "SELECT 1 FROM employees.login WHERE username = ?", username)
                        || existsIn(connection, "SELECT 1 FROM employeeinfo.hr_user WHERE username = ?", username)) {
                    throw new IllegalArgumentException("That username is already registered.");
                }
                if (existsIn(connection,
                        "SELECT 1 FROM employeeinfo.account_request WHERE username = ? AND status = 'PENDING'",
                        username)) {
                    throw new IllegalArgumentException("A pending registration already exists for that username.");
                }
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO employeeinfo.account_request "
                                + "(username, password_hash, employee_code, full_name, email, phone, requested_role, status) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING')")) {
                    insert.setString(1, username);
                    insert.setString(2, passwordHash);
                    insert.setString(3, employeeCode);
                    insert.setString(4, fullName);
                    insert.setString(5, email);
                    insert.setString(6, phone);
                    insert.setString(7, requestedRole.name());
                    insert.executeUpdate();
                }
                JdbcHelper.notifyRole(connection, "ADMIN", "ACTION", "New account registration",
                        fullName + " (" + username + ") requested a " + requestedRole + " account.",
                        "Account Requests");
                JdbcHelper.audit(connection, username, "ACCOUNT_REQUEST_SUBMITTED", "SECURITY",
                        username, "SUCCESS", requestedRole.name());
                connection.commit();
            } catch (Exception ex) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof SQLException sqlEx) {
                    throw sqlEx;
                }
                if (ex instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw new IllegalStateException(ex.getMessage(), ex);
            }
        }
    }

    public TableData listRegistrationRequests(Session session, String statusFilter) throws SQLException {
        String base = "SELECT ar.id AS ID, ar.username AS Username, ar.full_name AS FullName, "
                + "ar.employee_code AS EnteredCode, ar.email AS Email, ar.phone AS Phone, "
                + "ar.requested_role AS RequestedRole, ar.status AS Status, "
                + "COALESCE(ar.employee_id, matched.id) AS MatchedEmployeeID, "
                + "CASE WHEN COALESCE(ar.employee_id, matched.id) IS NULL THEN '' "
                + "ELSE CONCAT(COALESCE(linked.firstname, matched.firstname), ' ', COALESCE(linked.lastname, matched.lastname)) END AS MatchedEmployee, "
                + "ar.reviewed_by AS ReviewedBy, ar.decision_note AS DecisionNote, ar.created_at AS RequestedAt "
                + "FROM employeeinfo.account_request ar "
                + "LEFT JOIN employeeinfo.employee linked ON linked.id = ar.employee_id "
                + "LEFT JOIN employeeinfo.employee matched ON ar.employee_id IS NULL "
                + "AND ar.employee_code <> '' "
                + "AND matched.employee_code COLLATE utf8mb4_general_ci = ar.employee_code COLLATE utf8mb4_general_ci ";
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            return JdbcHelper.read(session, base + "WHERE ar.status = ? ORDER BY ar.id DESC", statusFilter);
        }
        return JdbcHelper.read(session, base + "ORDER BY ar.id DESC");
    }

    public void approveRegistrationRequest(Session session, long requestId, Integer employeeId,
                                           Role assignedRole, String note) {
        JdbcHelper.inTransaction(session, connection -> {
            String username;
            String passwordHash;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT username, password_hash, status FROM employeeinfo.account_request WHERE id = ? FOR UPDATE")) {
                lookup.setLong(1, requestId);
                try (ResultSet rs = lookup.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Registration request not found.");
                    }
                    if (!"PENDING".equals(rs.getString(3))) {
                        throw new IllegalArgumentException("Only PENDING registration requests can be approved.");
                    }
                    username = rs.getString(1);
                    passwordHash = rs.getString(2);
                }
            }

            if (existsIn(connection, "SELECT 1 FROM employees.login WHERE username = ?", username)
                    || existsIn(connection, "SELECT 1 FROM employeeinfo.hr_user WHERE username = ?", username)) {
                throw new IllegalArgumentException("Username '" + username + "' already exists in active accounts.");
            }
            if (employeeId != null && existsIn(connection,
                    "SELECT 1 FROM employeeinfo.hr_user WHERE employee_id = ?", employeeId)) {
                throw new IllegalArgumentException("Selected employee is already linked to another login account.");
            }

            try (PreparedStatement loginInsert = connection.prepareStatement(
                    "INSERT INTO employees.login (username, password, role) VALUES (?, ?, ?)")) {
                loginInsert.setString(1, username);
                loginInsert.setString(2, passwordHash);
                loginInsert.setString(3, assignedRole.name());
                loginInsert.executeUpdate();
            }

            try (PreparedStatement hrInsert = connection.prepareStatement(
                    "INSERT INTO employeeinfo.hr_user (username, role, employee_id, active, must_change_password) "
                            + "VALUES (?, ?, ?, TRUE, FALSE)")) {
                hrInsert.setString(1, username);
                hrInsert.setString(2, assignedRole.name());
                if (employeeId == null) {
                    hrInsert.setNull(3, Types.INTEGER);
                } else {
                    hrInsert.setInt(3, employeeId);
                }
                hrInsert.executeUpdate();
            }

            try (PreparedStatement reqUpdate = connection.prepareStatement(
                    "UPDATE employeeinfo.account_request SET status = 'APPROVED', employee_id = ?, "
                            + "requested_role = ?, decision_note = ?, reviewed_by = ?, reviewed_at = CURRENT_TIMESTAMP "
                            + "WHERE id = ?")) {
                if (employeeId == null) {
                    reqUpdate.setNull(1, Types.INTEGER);
                } else {
                    reqUpdate.setInt(1, employeeId);
                }
                reqUpdate.setString(2, assignedRole.name());
                reqUpdate.setString(3, note == null ? "" : note);
                reqUpdate.setString(4, session.username());
                reqUpdate.setLong(5, requestId);
                reqUpdate.executeUpdate();
            }

            JdbcHelper.notifyUser(connection, username, "OK", "Account approved",
                    "Welcome! Your " + assignedRole + " account has been verified and activated.",
                    "Dashboard");
            JdbcHelper.audit(connection, session.username(), "ACCOUNT_REQUEST_APPROVED", "SECURITY",
                    username, "SUCCESS", "role=" + assignedRole + " emp=" + employeeId);
            return null;
        });
    }

    public void rejectRegistrationRequest(Session session, long requestId, String note) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE employeeinfo.account_request SET status = 'REJECTED', decision_note = ?, "
                            + "reviewed_by = ?, reviewed_at = CURRENT_TIMESTAMP "
                            + "WHERE id = ? AND status = 'PENDING'")) {
                update.setString(1, note == null ? "" : note);
                update.setString(2, session.username());
                update.setLong(3, requestId);
                if (update.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Pending registration request not found.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "ACCOUNT_REQUEST_REJECTED", "request:" + requestId);
            return null;
        });
    }

    public TableData listAccounts(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT u.username AS Username, u.role AS Role, u.employee_id AS EmployeeID, "
                        + "CONCAT(COALESCE(e.firstname, ''), ' ', COALESCE(e.lastname, '')) AS EmployeeName, "
                        + "u.active AS Active, u.must_change_password AS PasswordResetRequired "
                        + "FROM employeeinfo.hr_user u "
                        + "LEFT JOIN employeeinfo.employee e ON e.id = u.employee_id "
                        + "ORDER BY u.username");
    }

    public TableData listLegacyUnlinkedAccounts(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT l.username AS Username, COUNT(*) AS LoginRows "
                        + "FROM employees.login l "
                        + "LEFT JOIN employeeinfo.hr_user u ON u.username = l.username COLLATE utf8mb4_general_ci "
                        + "WHERE u.username IS NULL "
                        + "GROUP BY l.username ORDER BY l.username");
    }

    public void changePassword(Session session, char[] current, char[] replacement) {
        JdbcHelper.inTransaction(session, true, connection -> {
            AccountPasswords.change(connection, session.username(), current, replacement);
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE employeeinfo.hr_user SET must_change_password = FALSE WHERE username = ? AND active = TRUE")) {
                statement.setString(1, session.username());
                if (statement.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Account is no longer active.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "PASSWORD_CHANGED", session.username());
            return null;
        });
    }

    public void upsertAccount(Session session, String username, Role role, Integer linkedEmployee,
                              String passwordHash, boolean active) {
        JdbcHelper.inTransaction(session, connection -> {
            boolean exists;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT username FROM employeeinfo.hr_user WHERE username = ? FOR UPDATE")) {
                lookup.setString(1, username);
                try (ResultSet result = lookup.executeQuery()) {
                    exists = result.next();
                }
            }
            String sql = exists
                    ? "UPDATE employeeinfo.hr_user SET role = ?, employee_id = ?, active = ?, must_change_password = TRUE WHERE username = ?"
                    : "INSERT INTO employeeinfo.hr_user (role, employee_id, active, username, must_change_password) VALUES (?, ?, ?, ?, TRUE)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, role.name());
                if (linkedEmployee == null) {
                    statement.setNull(2, Types.INTEGER);
                } else {
                    statement.setInt(2, linkedEmployee);
                }
                statement.setBoolean(3, active);
                statement.setString(4, username);
                statement.executeUpdate();
            }

            int count;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT COUNT(*) FROM employees.login WHERE username = ?")) {
                lookup.setString(1, username);
                try (ResultSet result = lookup.executeQuery()) {
                    result.next();
                    count = result.getInt(1);
                }
            }
            if (count > 1) {
                throw new IllegalArgumentException("Duplicate legacy login records must be resolved before linking this account.");
            }
            if (count == 0) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO employees.login (username, password, role) VALUES (?, ?, ?)")) {
                    statement.setString(1, username);
                    statement.setString(2, passwordHash);
                    statement.setString(3, role.name());
                    statement.executeUpdate();
                }
            } else {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE employees.login SET password = ?, role = ? WHERE username = ?")) {
                    statement.setString(1, passwordHash);
                    statement.setString(2, role.name());
                    statement.setString(3, username);
                    statement.executeUpdate();
                }
            }
            JdbcHelper.audit(connection, session.username(), "ACCOUNT_UPDATED", username);
            return null;
        });
    }

    private static boolean existsIn(Connection connection, String sql, Object param) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setObject(1, param);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }
}
