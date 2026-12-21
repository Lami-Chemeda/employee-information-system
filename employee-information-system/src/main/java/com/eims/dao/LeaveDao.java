package com.eims.dao;

import com.eims.config.ConnectionPool;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.LeaveBalance;
import com.eims.model.HrModels.LeavePolicy;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Data access for leave policies, holidays, balance ledgers, and two-stage approvals.
 */
public final class LeaveDao {
    public List<LeavePolicy> listPolicies(Session session) throws SQLException {
        List<LeavePolicy> policies = new ArrayList<>();
        try (Connection connection = ConnectionPool.borrow()) {
            JdbcHelper.ensureActive(connection, session, false, false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT code, display_name, annual_quota, paid, active, carry_forward_max, requires_document "
                            + "FROM employeeinfo.leave_type_policy ORDER BY code");
                 ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    policies.add(new LeavePolicy(
                            rs.getString(1), rs.getString(2), rs.getInt(3), rs.getBoolean(4),
                            rs.getBoolean(5), rs.getInt(6), rs.getBoolean(7)));
                }
            }
        }
        return policies;
    }

    public TableData listPoliciesTable(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT code AS Code, display_name AS LeaveType, annual_quota AS AnnualQuotaDays, "
                        + "carry_forward_max AS CarryForwardMax, paid AS Paid, "
                        + "requires_document AS RequiresDoc, active AS Active "
                        + "FROM employeeinfo.leave_type_policy ORDER BY code");
    }

    public void savePolicy(Session session, String code, String displayName, int annualQuota,
                           int carryForwardMax, boolean paid, boolean requiresDocument, boolean active) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "INSERT INTO employeeinfo.leave_type_policy "
                            + "(code, display_name, annual_quota, carry_forward_max, paid, requires_document, active) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE display_name = VALUES(display_name), "
                            + "annual_quota = VALUES(annual_quota), carry_forward_max = VALUES(carry_forward_max), "
                            + "paid = VALUES(paid), requires_document = VALUES(requires_document), active = VALUES(active)")) {
                stmt.setString(1, code);
                stmt.setString(2, displayName);
                stmt.setInt(3, annualQuota);
                stmt.setInt(4, carryForwardMax);
                stmt.setBoolean(5, paid);
                stmt.setBoolean(6, requiresDocument);
                stmt.setBoolean(7, active);
                stmt.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "LEAVE_POLICY_SAVED", "LEAVE",
                    code, "SUCCESS", displayName + " quota=" + annualQuota);
            return null;
        });
    }

    public TableData listHolidays(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT holiday_date AS HolidayDate, name AS Name FROM employeeinfo.holiday ORDER BY holiday_date");
    }

    public void saveHoliday(Session session, LocalDate date, String name) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "INSERT INTO employeeinfo.holiday (holiday_date, name) VALUES (?, ?) "
                            + "ON DUPLICATE KEY UPDATE name = VALUES(name)")) {
                stmt.setDate(1, Date.valueOf(date));
                stmt.setString(2, name);
                stmt.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "HOLIDAY_SAVED", "LEAVE",
                    date.toString(), "SUCCESS", name);
            return null;
        });
    }

    public void deleteHoliday(Session session, LocalDate date) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "DELETE FROM employeeinfo.holiday WHERE holiday_date = ?")) {
                stmt.setDate(1, Date.valueOf(date));
                if (stmt.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Holiday not found.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "HOLIDAY_DELETED", "LEAVE",
                    date.toString(), "SUCCESS", "");
            return null;
        });
    }

    public List<LeaveBalance> getBalances(Session session, int employeeId, int year) throws SQLException {
        List<LeaveBalance> balances = new ArrayList<>();
        try (Connection connection = ConnectionPool.borrow()) {
            JdbcHelper.ensureActive(connection, session, false, false);
            String sql = "SELECT p.code, p.display_name, p.annual_quota, "
                    + "COALESCE((SELECT SUM(lr.working_days) FROM employeeinfo.leave_request lr "
                    + "WHERE (UPPER(lr.leave_type) = p.code OR LOWER(lr.leave_type) = LOWER(p.display_name)) "
                    + "AND lr.employee_id = ? AND YEAR(lr.start_date) = ? AND lr.status = 'APPROVED'), 0) AS used_days, "
                    + "COALESCE((SELECT SUM(lr.working_days) FROM employeeinfo.leave_request lr "
                    + "WHERE (UPPER(lr.leave_type) = p.code OR LOWER(lr.leave_type) = LOWER(p.display_name)) "
                    + "AND lr.employee_id = ? AND YEAR(lr.start_date) = ? AND lr.status IN ('PENDING_MANAGER', 'PENDING_HR')), 0) AS pending_days, "
                    + "COALESCE((SELECT SUM(tx.delta_days) FROM employeeinfo.leave_balance_tx tx "
                    + "WHERE tx.employee_id = ? AND tx.leave_type = p.code AND tx.leave_year = ? "
                    + "AND tx.tx_type IN ('ACCRUAL', 'CARRY_FORWARD', 'MANUAL_ADJUSTMENT')), 0) AS adj_days "
                    + "FROM employeeinfo.leave_type_policy p "
                    + "WHERE p.active = TRUE ORDER BY p.code";
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                stmt.setInt(1, employeeId);
                stmt.setInt(2, year);
                stmt.setInt(3, employeeId);
                stmt.setInt(4, year);
                stmt.setInt(5, employeeId);
                stmt.setInt(6, year);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        balances.add(new LeaveBalance(
                                rs.getString(1), rs.getString(2), rs.getInt(3),
                                rs.getInt(4), rs.getInt(5), rs.getInt(6)));
                    }
                }
            }
        }
        return balances;
    }

    public TableData listBalancesTable(Session session, int employeeId, int year) throws SQLException {
        List<LeaveBalance> balances = getBalances(session, employeeId, year);
        String[] columns = {"Code", "LeaveType", "AnnualQuota", "Adjustments", "UsedDays", "PendingDays", "RemainingDays"};
        List<Object[]> rows = new ArrayList<>(balances.size());
        for (LeaveBalance b : balances) {
            rows.add(new Object[]{
                    b.code(), b.displayName(), b.quota(), b.adjustmentDays(),
                    b.usedDays(), b.pendingDays(), b.remainingDays()
            });
        }
        return new TableData(columns, rows);
    }

    public TableData listBalanceTransactions(Session session, Integer employeeId) throws SQLException {
        String base = "SELECT tx.id AS ID, tx.employee_id AS EmployeeID, "
                + "CONCAT(e.firstname, ' ', e.lastname) AS Employee, "
                + "tx.leave_type AS LeaveType, tx.leave_year AS Year, tx.delta_days AS DeltaDays, "
                + "tx.tx_type AS TransactionType, tx.note AS Note, tx.created_by AS CreatedBy, tx.created_at AS CreatedAt "
                + "FROM employeeinfo.leave_balance_tx tx "
                + "JOIN employeeinfo.employee e ON e.id = tx.employee_id ";
        if (session.hasRole(Role.ADMIN, Role.HR) && employeeId == null) {
            return JdbcHelper.read(session, base + "ORDER BY tx.id DESC LIMIT 500");
        }
        int target = employeeId == null ? session.employeeId() : employeeId;
        return JdbcHelper.read(session, base + "WHERE tx.employee_id = ? ORDER BY tx.id DESC", target);
    }

    public void adjustBalance(Session session, int employeeId, String leaveType, int year,
                              int deltaDays, String txType, String note) {
        JdbcHelper.inTransaction(session, connection -> {
            insertBalanceTx(connection, employeeId, leaveType, year, deltaDays, txType, note, session.username());
            JdbcHelper.audit(connection, session.username(), "LEAVE_BALANCE_ADJUSTED", "LEAVE",
                    "employee:" + employeeId, "SUCCESS",
                    leaveType + " " + year + " (" + deltaDays + " days): " + note);
            return null;
        });
    }

    public TableData listRequests(Session session, String statusFilter) throws SQLException {
        String base = "SELECT lr.id AS ID, lr.employee_id AS EmployeeID, "
                + "CONCAT(e.firstname, ' ', e.lastname) AS Employee, "
                + "lr.start_date AS StartDate, lr.end_date AS EndDate, lr.working_days AS WorkingDays, "
                + "lr.leave_type AS LeaveType, lr.status AS Status, lr.reason AS Reason, "
                + "lr.attachment_path AS Attachment, lr.manager_decision_by AS ManagerBy, "
                + "lr.hr_decision_by AS HrBy, lr.decision_note AS DecisionNote, lr.created_at AS RequestedAt "
                + "FROM employeeinfo.leave_request lr "
                + "JOIN employeeinfo.employee e ON e.id = lr.employee_id ";
        boolean hasFilter = statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter);
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            if (hasFilter) {
                return JdbcHelper.read(session, base + "WHERE lr.status = ? ORDER BY lr.id DESC", statusFilter);
            }
            return JdbcHelper.read(session, base + "ORDER BY lr.id DESC");
        }
        int id = session.employeeId();
        if (session.hasRole(Role.MANAGER)) {
            if (hasFilter) {
                return JdbcHelper.read(session,
                        base + "WHERE (lr.employee_id = ? OR lr.manager_id = ?) AND lr.status = ? ORDER BY lr.id DESC",
                        id, id, statusFilter);
            }
            return JdbcHelper.read(session,
                    base + "WHERE lr.employee_id = ? OR lr.manager_id = ? ORDER BY lr.id DESC", id, id);
        }
        if (hasFilter) {
            return JdbcHelper.read(session,
                    base + "WHERE lr.employee_id = ? AND lr.status = ? ORDER BY lr.id DESC", id, statusFilter);
        }
        return JdbcHelper.read(session, base + "WHERE lr.employee_id = ? ORDER BY lr.id DESC", id);
    }

    public void requestLeave(Session session, int employeeId, LocalDate from, LocalDate to,
                             String leaveTypeCode, String reason, String attachmentPath) {
        JdbcHelper.inTransaction(session, connection -> {
            Set<LocalDate> holidays = loadHolidays(connection, from, to);
            int workingDays = countWorkingDays(from, to, holidays);
            if (workingDays <= 0) {
                throw new IllegalArgumentException("Selected range contains only weekends or public holidays.");
            }

            try (PreparedStatement overlap = connection.prepareStatement(
                    "SELECT COUNT(*) FROM employeeinfo.leave_request "
                            + "WHERE employee_id = ? AND status IN ('PENDING_MANAGER', 'PENDING_HR', 'APPROVED') "
                            + "AND start_date <= ? AND end_date >= ?")) {
                overlap.setInt(1, employeeId);
                overlap.setDate(2, Date.valueOf(to));
                overlap.setDate(3, Date.valueOf(from));
                try (ResultSet rs = overlap.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) {
                        throw new IllegalArgumentException("You already have an active or approved leave overlapping these dates.");
                    }
                }
            }

            String resolvedCode = leaveTypeCode.trim().toUpperCase(java.util.Locale.ROOT);
            int quota = -1;
            boolean requiresDoc = false;
            try (PreparedStatement policyStmt = connection.prepareStatement(
                    "SELECT annual_quota, requires_document FROM employeeinfo.leave_type_policy WHERE code = ? AND active = TRUE")) {
                policyStmt.setString(1, resolvedCode);
                try (ResultSet rs = policyStmt.executeQuery()) {
                    if (rs.next()) {
                        quota = rs.getInt(1);
                        requiresDoc = rs.getBoolean(2);
                    }
                }
            }
            if (requiresDoc && (attachmentPath == null || attachmentPath.isBlank())) {
                throw new IllegalArgumentException(resolvedCode + " leave requires a supporting document attachment.");
            }
            if (quota >= 0) {
                int usedOrPending = 0;
                try (PreparedStatement usedStmt = connection.prepareStatement(
                        "SELECT COALESCE(SUM(working_days), 0) FROM employeeinfo.leave_request "
                                + "WHERE employee_id = ? AND UPPER(leave_type) = ? AND YEAR(start_date) = ? "
                                + "AND status IN ('PENDING_MANAGER', 'PENDING_HR', 'APPROVED')")) {
                    usedStmt.setInt(1, employeeId);
                    usedStmt.setString(2, resolvedCode);
                    usedStmt.setInt(3, from.getYear());
                    try (ResultSet rs = usedStmt.executeQuery()) {
                        if (rs.next()) {
                            usedOrPending = rs.getInt(1);
                        }
                    }
                }
                int adjustments = 0;
                try (PreparedStatement adjStmt = connection.prepareStatement(
                        "SELECT COALESCE(SUM(delta_days), 0) FROM employeeinfo.leave_balance_tx "
                                + "WHERE employee_id = ? AND leave_type = ? AND leave_year = ? "
                                + "AND tx_type IN ('ACCRUAL', 'CARRY_FORWARD', 'MANUAL_ADJUSTMENT')")) {
                    adjStmt.setInt(1, employeeId);
                    adjStmt.setString(2, resolvedCode);
                    adjStmt.setInt(3, from.getYear());
                    try (ResultSet rs = adjStmt.executeQuery()) {
                        if (rs.next()) {
                            adjustments = rs.getInt(1);
                        }
                    }
                }
                int available = Math.max(0, quota + adjustments - usedOrPending);
                if (workingDays > available) {
                    throw new IllegalArgumentException(
                            "Insufficient " + resolvedCode + " balance. Available: "
                                    + available + " days, requested: " + workingDays + " days.");
                }
            }

            Integer managerId = null;
            try (PreparedStatement mgrLookup = connection.prepareStatement(
                    "SELECT p.manager_id FROM employeeinfo.hr_profile p "
                            + "JOIN employeeinfo.hr_user m ON m.employee_id = p.manager_id AND m.role = 'MANAGER' AND m.active = TRUE "
                            + "WHERE p.employee_id = ? AND p.manager_id <> p.employee_id")) {
                mgrLookup.setInt(1, employeeId);
                try (ResultSet rs = mgrLookup.executeQuery()) {
                    if (rs.next()) {
                        managerId = rs.getInt(1);
                    }
                }
            }
            if (managerId == null) {
                throw new IllegalArgumentException("An active manager must be assigned before requesting leave.");
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO employeeinfo.leave_request "
                            + "(employee_id, manager_id, start_date, end_date, working_days, leave_type, reason, attachment_path, status) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING_MANAGER')")) {
                statement.setInt(1, employeeId);
                statement.setInt(2, managerId);
                statement.setDate(3, Date.valueOf(from));
                statement.setDate(4, Date.valueOf(to));
                statement.setInt(5, workingDays);
                statement.setString(6, resolvedCode);
                statement.setString(7, reason);
                statement.setString(8, attachmentPath == null ? "" : attachmentPath);
                statement.executeUpdate();
            }
            JdbcHelper.notifyEmployee(connection, managerId, "ACTION", "New team leave request",
                    "Employee #" + employeeId + " requested " + workingDays + " day(s) of " + resolvedCode + " leave.",
                    "Leave & Holidays");
            JdbcHelper.audit(connection, session.username(), "LEAVE_REQUESTED", "LEAVE",
                    "employee:" + employeeId, "SUCCESS",
                    resolvedCode + " " + from + ".." + to + " (" + workingDays + "d)");
            return null;
        });
    }

    public void decideLeave(Session session, int requestId, boolean approve, String note) {
        if (!approve && (note == null || note.isBlank())) {
            throw new IllegalArgumentException("Please provide a rejection reason.");
        }
        JdbcHelper.inTransaction(session, connection -> {
            int empId = 0;
            String leaveType = "";
            LocalDate startDate = LocalDate.now();
            int workingDays = 0;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT employee_id, leave_type, start_date, working_days FROM employeeinfo.leave_request WHERE id = ? FOR UPDATE")) {
                lookup.setInt(1, requestId);
                try (ResultSet rs = lookup.executeQuery()) {
                    if (rs.next()) {
                        empId = rs.getInt(1);
                        leaveType = rs.getString(2);
                        startDate = rs.getDate(3).toLocalDate();
                        workingDays = rs.getInt(4);
                    }
                }
            }

            String sql;
            String decision;
            if (session.hasRole(Role.MANAGER)) {
                sql = "UPDATE employeeinfo.leave_request SET status = ?, manager_decision_by = ?, decision_note = ? "
                        + "WHERE id = ? AND status = 'PENDING_MANAGER' AND manager_id = ? AND employee_id <> ?";
                decision = approve ? "PENDING_HR" : "REJECTED_MANAGER";
            } else {
                sql = "UPDATE employeeinfo.leave_request SET status = ?, hr_decision_by = ?, decision_note = ? "
                        + "WHERE id = ? AND status = 'PENDING_HR' AND employee_id <> ? "
                        + "AND (manager_decision_by IS NULL OR manager_decision_by <> ?)";
                decision = approve ? "APPROVED" : "REJECTED_HR";
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, decision);
                statement.setString(2, session.username());
                statement.setString(3, note == null ? "" : note);
                statement.setInt(4, requestId);
                if (session.hasRole(Role.MANAGER)) {
                    statement.setInt(5, session.employeeId());
                    statement.setInt(6, session.employeeId());
                } else {
                    statement.setInt(5, session.employeeId() == null ? -1 : session.employeeId());
                    statement.setString(6, session.username());
                }
                if (statement.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Request is not awaiting your approval or is not assigned to you.");
                }
            }

            if ("PENDING_HR".equals(decision)) {
                JdbcHelper.notifyRole(connection, "HR", "ACTION", "Leave awaiting HR approval",
                        "Leave request #" + requestId + " was approved by manager and needs final HR review.",
                        "Leave & Holidays");
            } else if ("APPROVED".equals(decision)) {
                insertBalanceTx(connection, empId, leaveType.toUpperCase(java.util.Locale.ROOT),
                        startDate.getYear(), -workingDays, "LEAVE_APPROVED",
                        "Approved leave request #" + requestId, session.username());
                JdbcHelper.notifyEmployee(connection, empId, "OK", "Leave request approved",
                        "Your " + leaveType + " leave request #" + requestId + " was approved.",
                        "Leave & Holidays");
            } else {
                JdbcHelper.notifyEmployee(connection, empId, "WARN", "Leave request rejected",
                        "Your leave request #" + requestId + " was rejected.", "Leave & Holidays");
            }

            JdbcHelper.audit(connection, session.username(), "LEAVE_" + decision, "LEAVE",
                    "request:" + requestId, "SUCCESS", note == null ? "" : note);
            return null;
        });
    }

    public void cancelLeave(Session session, int requestId, int employeeId) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "UPDATE employeeinfo.leave_request SET status = 'CANCELLED' "
                            + "WHERE id = ? AND employee_id = ? AND status IN ('PENDING_MANAGER', 'PENDING_HR')")) {
                stmt.setInt(1, requestId);
                stmt.setInt(2, employeeId);
                if (stmt.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Only your own pending leave requests can be cancelled.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "LEAVE_CANCELLED", "LEAVE",
                    "request:" + requestId, "SUCCESS", "");
            return null;
        });
    }

    public static int countWorkingDays(LocalDate start, LocalDate end, Set<LocalDate> holidays) {
        if (start == null || end == null || start.isAfter(end)) {
            return 0;
        }
        int days = 0;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            DayOfWeek dow = d.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidays.contains(d)) {
                days++;
            }
        }
        return days;
    }

    private static void insertBalanceTx(Connection connection, int employeeId, String leaveType, int year,
                                        int deltaDays, String txType, String note, String actor) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "INSERT INTO employeeinfo.leave_balance_tx "
                        + "(employee_id, leave_type, leave_year, delta_days, tx_type, note, created_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            stmt.setInt(1, employeeId);
            stmt.setString(2, leaveType);
            stmt.setInt(3, year);
            stmt.setInt(4, deltaDays);
            stmt.setString(5, txType);
            stmt.setString(6, note == null ? "" : note);
            stmt.setString(7, actor);
            stmt.executeUpdate();
        }
    }

    private static Set<LocalDate> loadHolidays(Connection connection, LocalDate from, LocalDate to) throws SQLException {
        Set<LocalDate> holidays = new HashSet<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT holiday_date FROM employeeinfo.holiday WHERE holiday_date BETWEEN ? AND ?")) {
            stmt.setDate(1, Date.valueOf(from));
            stmt.setDate(2, Date.valueOf(to));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    holidays.add(rs.getDate(1).toLocalDate());
                }
            }
        }
        return holidays;
    }
}
