package com.eims.dao;

import com.eims.config.ConnectionPool;
import com.eims.model.CoreModels.DashboardMetrics;
import com.eims.model.CoreModels.NotificationItem;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates role-specific KPI metrics, action inbox notifications, and enriched audit history.
 */
public final class DashboardDao {
    public DashboardMetrics loadDashboard(Session session, String departmentFilter) throws SQLException {
        SettingsAndCommsDao settingsDao = new SettingsAndCommsDao();
        try (Connection connection = ConnectionPool.borrow()) {
            JdbcHelper.ensureActive(connection, session, false, false);
            String currency = settingsDao.loadPayrollPolicy(connection).currencySymbol();
            int unreadCount = scalarIntSafe(connection,
                    "SELECT COUNT(*) FROM employeeinfo.notification WHERE recipient_username = ? AND is_read = FALSE",
                    session.username());

            if (session.hasRole(Role.ADMIN, Role.HR)) {
                return loadOrgDashboard(connection, session, departmentFilter, currency, unreadCount);
            }
            if (session.role() == Role.MANAGER && session.employeeId() != null) {
                return loadManagerDashboard(connection, session, currency, unreadCount);
            }
            return loadStaffDashboard(connection, session, currency, unreadCount);
        }
    }

    private DashboardMetrics loadOrgDashboard(Connection connection, Session session,
                                              String deptFilter, String currency, int unreadCount)
            throws SQLException {
        boolean hasDept = deptFilter != null && !deptFilter.isBlank() && !"ALL".equalsIgnoreCase(deptFilter);
        String deptJoin = "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = e.id "
                + "LEFT JOIN employeeinfo.department d ON d.id = p.department_id ";
        String deptWhere = hasDept
                ? "AND COALESCE(NULLIF(COALESCE(d.name, p.department), ''), 'Unassigned') = ? "
                : "";

        int totalEmployees = hasDept
                ? scalarInt(connection,
                        "SELECT COUNT(*) FROM employeeinfo.employee e " + deptJoin
                                + "WHERE e.deleted_at IS NULL " + deptWhere, deptFilter)
                : scalarInt(connection, "SELECT COUNT(*) FROM employeeinfo.employee WHERE deleted_at IS NULL");

        int activeEmployees = hasDept
                ? scalarInt(connection,
                        "SELECT COUNT(*) FROM employeeinfo.employee e " + deptJoin
                                + "WHERE e.deleted_at IS NULL AND COALESCE(p.employment_status, 'ACTIVE') = 'ACTIVE' "
                                + deptWhere, deptFilter)
                : scalarInt(connection,
                        "SELECT COUNT(*) FROM employeeinfo.employee e "
                                + "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = e.id "
                                + "WHERE e.deleted_at IS NULL AND COALESCE(p.employment_status, 'ACTIVE') = 'ACTIVE'");

        int onLeaveToday = scalarInt(connection,
                "SELECT COUNT(DISTINCT employee_id) FROM employeeinfo.leave_request "
                        + "WHERE status = 'APPROVED' AND CURRENT_DATE BETWEEN start_date AND end_date");
        int departmentsCount = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.department WHERE active = TRUE");
        int pendingLeave = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.leave_request WHERE status IN ('PENDING_MANAGER', 'PENDING_HR')");
        int checkedInToday = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.attendance WHERE work_date = CURRENT_DATE");
        BigDecimal payrollTotal = hasDept
                ? scalarDecimal(connection,
                        "SELECT COALESCE(SUM(e.salary), 0.00) FROM employeeinfo.employee e " + deptJoin
                                + "WHERE e.deleted_at IS NULL " + deptWhere, deptFilter)
                : scalarDecimal(connection,
                        "SELECT COALESCE(SUM(e.salary), 0.00) FROM employeeinfo.employee e WHERE e.deleted_at IS NULL");
        int expiringDocs = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.employee_document "
                        + "WHERE expiry_date IS NOT NULL AND expiry_date <= DATE_ADD(CURRENT_DATE, INTERVAL 30 DAY)");

        Map<String, Integer> deptMap = new LinkedHashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT COALESCE(NULLIF(COALESCE(d.name, p.department), ''), 'Unassigned') AS dept, COUNT(*) "
                        + "FROM employeeinfo.employee e " + deptJoin
                        + "WHERE e.deleted_at IS NULL "
                        + "GROUP BY dept ORDER BY COUNT(*) DESC, dept");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                deptMap.put(rs.getString(1), rs.getInt(2));
            }
        }

        List<NotificationItem> notifications = buildNotifications(connection, session, expiringDocs);
        return new DashboardMetrics(
                hasDept ? "Department: " + deptFilter : "Organization Overview",
                totalEmployees, activeEmployees, onLeaveToday, departmentsCount, pendingLeave,
                checkedInToday, payrollTotal, expiringDocs, unreadCount, currency, deptMap, notifications);
    }

    private DashboardMetrics loadManagerDashboard(Connection connection, Session session,
                                                  String currency, int unreadCount) throws SQLException {
        int mgrId = session.employeeId();
        int teamCount = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.hr_profile p JOIN employeeinfo.employee e ON e.id = p.employee_id "
                        + "WHERE e.deleted_at IS NULL AND p.manager_id = ?", mgrId);
        int teamCheckedIn = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.attendance a "
                        + "JOIN employeeinfo.hr_profile p ON p.employee_id = a.employee_id "
                        + "WHERE p.manager_id = ? AND a.work_date = CURRENT_DATE", mgrId);
        int teamPendingLeave = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.leave_request "
                        + "WHERE manager_id = ? AND status = 'PENDING_MANAGER'", mgrId);
        int teamOnLeave = scalarInt(connection,
                "SELECT COUNT(DISTINCT lr.employee_id) FROM employeeinfo.leave_request lr "
                        + "JOIN employeeinfo.hr_profile p ON p.employee_id = lr.employee_id "
                        + "WHERE p.manager_id = ? AND lr.status = 'APPROVED' AND CURRENT_DATE BETWEEN lr.start_date AND lr.end_date",
                mgrId);

        Map<String, Integer> teamByStatus = new LinkedHashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT COALESCE(p.employment_status, 'ACTIVE') AS st, COUNT(*) "
                        + "FROM employeeinfo.hr_profile p JOIN employeeinfo.employee e ON e.id = p.employee_id "
                        + "WHERE e.deleted_at IS NULL AND p.manager_id = ? GROUP BY st")) {
            stmt.setInt(1, mgrId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    teamByStatus.put(rs.getString(1), rs.getInt(2));
                }
            }
        }
        List<NotificationItem> notifications = buildNotifications(connection, session, 0);
        return new DashboardMetrics(
                "Team Overview", teamCount, teamCount, teamOnLeave, 1,
                teamPendingLeave, teamCheckedIn, BigDecimal.ZERO, 0, unreadCount, currency,
                teamByStatus, notifications);
    }

    private DashboardMetrics loadStaffDashboard(Connection connection, Session session,
                                                String currency, int unreadCount) throws SQLException {
        int empId = session.employeeId() == null ? -1 : session.employeeId();
        int monthDays = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.attendance "
                        + "WHERE employee_id = ? AND YEAR(work_date) = YEAR(CURRENT_DATE) "
                        + "AND MONTH(work_date) = MONTH(CURRENT_DATE)", empId);
        int myPendingLeave = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.leave_request "
                        + "WHERE employee_id = ? AND status IN ('PENDING_MANAGER', 'PENDING_HR')", empId);
        int checkedInToday = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.attendance "
                        + "WHERE employee_id = ? AND work_date = CURRENT_DATE", empId);
        BigDecimal latestNetPay = scalarDecimal(connection,
                "SELECT COALESCE((SELECT pe.net_pay FROM employeeinfo.payroll_entry pe "
                        + "JOIN employeeinfo.payroll_run r ON r.id = pe.run_id "
                        + "WHERE pe.employee_id = ? AND r.status = 'FINALIZED' "
                        + "ORDER BY r.pay_year DESC, r.pay_month DESC LIMIT 1), 0.00)", empId);
        int myExpiringDocs = scalarInt(connection,
                "SELECT COUNT(*) FROM employeeinfo.employee_document "
                        + "WHERE employee_id = ? AND expiry_date IS NOT NULL "
                        + "AND expiry_date <= DATE_ADD(CURRENT_DATE, INTERVAL 30 DAY)", empId);

        Map<String, Integer> leaveChart = new LinkedHashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT p.display_name, GREATEST(0, p.annual_quota - COALESCE(SUM(CASE WHEN lr.status = 'APPROVED' "
                        + "THEN lr.working_days ELSE 0 END), 0)) AS rem "
                        + "FROM employeeinfo.leave_type_policy p "
                        + "LEFT JOIN employeeinfo.leave_request lr ON UPPER(lr.leave_type) = p.code "
                        + "AND lr.employee_id = ? AND YEAR(lr.start_date) = YEAR(CURRENT_DATE) "
                        + "WHERE p.active = TRUE GROUP BY p.code, p.display_name, p.annual_quota ORDER BY rem DESC LIMIT 6")) {
            stmt.setInt(1, empId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    leaveChart.put(rs.getString(1), rs.getInt(2));
                }
            }
        }
        List<NotificationItem> notifications = buildNotifications(connection, session, myExpiringDocs);
        return new DashboardMetrics(
                "Personal Workspace", 1, monthDays, 0, 0,
                myPendingLeave, checkedInToday, latestNetPay, myExpiringDocs, unreadCount,
                currency, leaveChart, notifications);
    }

    public TableData listAuditEvents(Session session, String actionFilter, int page, int pageSize) throws SQLException {
        int safeSize = Math.max(10, Math.min(500, pageSize));
        int offset = Math.max(0, page) * safeSize;
        if (actionFilter != null && !actionFilter.isBlank() && !"ALL".equalsIgnoreCase(actionFilter)) {
            return JdbcHelper.read(session,
                    "SELECT id AS ID, occurred_at AS OccurredAt, actor AS Actor, action AS Action, "
                            + "module AS Module, target AS Target, outcome AS Outcome, details AS Details "
                            + "FROM employeeinfo.audit_event WHERE action = ? ORDER BY id DESC LIMIT ? OFFSET ?",
                    actionFilter, safeSize, offset);
        }
        return JdbcHelper.read(session,
                "SELECT id AS ID, occurred_at AS OccurredAt, actor AS Actor, action AS Action, "
                        + "module AS Module, target AS Target, outcome AS Outcome, details AS Details "
                        + "FROM employeeinfo.audit_event ORDER BY id DESC LIMIT ? OFFSET ?",
                safeSize, offset);
    }

    private List<NotificationItem> buildNotifications(Connection connection, Session session, int expiringDocs)
            throws SQLException {
        List<NotificationItem> items = new ArrayList<>();

        if (session.hasRole(Role.MANAGER) && session.employeeId() != null) {
            int mgrPending = scalarInt(connection,
                    "SELECT COUNT(*) FROM employeeinfo.leave_request WHERE status = 'PENDING_MANAGER' AND manager_id = ?",
                    session.employeeId());
            if (mgrPending > 0) {
                items.add(new NotificationItem("ACTION", "Leave awaiting your approval",
                        mgrPending + " team leave request(s) need manager review."));
            }
        }

        if (session.hasRole(Role.ADMIN, Role.HR)) {
            int hrPending = scalarInt(connection,
                    "SELECT COUNT(*) FROM employeeinfo.leave_request WHERE status = 'PENDING_HR'");
            if (hrPending > 0) {
                items.add(new NotificationItem("ACTION", "Leave awaiting HR approval",
                        hrPending + " leave request(s) approved by managers need final HR decision."));
            }
            if (expiringDocs > 0) {
                items.add(new NotificationItem("WARN", "Expiring employee documents",
                        expiringDocs + " document(s) are expired or expiring within 30 days."));
            }
            int unlinked = scalarInt(connection,
                    "SELECT COUNT(DISTINCT l.username) FROM employees.login l "
                            + "LEFT JOIN employeeinfo.hr_user u ON u.username = l.username COLLATE utf8mb4_general_ci "
                            + "WHERE u.username IS NULL");
            if (session.role() == Role.ADMIN && unlinked > 0) {
                items.add(new NotificationItem("INFO", "Unlinked legacy accounts",
                        unlinked + " login account(s) are not yet linked to employee records."));
            }
            if (session.role() == Role.ADMIN) {
                int pendingAccounts = scalarInt(connection,
                        "SELECT COUNT(*) FROM employeeinfo.account_request WHERE status = 'PENDING'");
                if (pendingAccounts > 0) {
                    items.add(new NotificationItem("ACTION", "Account registrations awaiting approval",
                            pendingAccounts + " employee account request(s) need admin verification."));
                }
            }
        }

        if (session.employeeId() != null) {
            int openCheckIn = scalarInt(connection,
                    "SELECT COUNT(*) FROM employeeinfo.attendance "
                            + "WHERE employee_id = ? AND work_date = CURRENT_DATE AND check_out IS NULL",
                    session.employeeId());
            if (openCheckIn > 0) {
                items.add(new NotificationItem("INFO", "Open attendance session",
                        "You are currently checked in today. Remember to check out before leaving."));
            }
            int ackReviews = scalarInt(connection,
                    "SELECT COUNT(*) FROM employeeinfo.performance_review "
                            + "WHERE employee_id = ? AND status = 'SUBMITTED'",
                    session.employeeId());
            if (ackReviews > 0) {
                items.add(new NotificationItem("ACTION", "New performance review",
                        ackReviews + " submitted performance review(s) awaiting your acknowledgement."));
            }
        }

        int unread = scalarIntSafe(connection,
                "SELECT COUNT(*) FROM employeeinfo.notification WHERE recipient_username = ? AND is_read = FALSE",
                session.username());
        if (unread > 0) {
            items.add(new NotificationItem("INFO", "Unread notifications",
                    "You have " + unread + " unread notification(s) in Notifications & Announcements."));
        }

        if (items.isEmpty()) {
            items.add(new NotificationItem("OK", "All caught up", "No pending actions or alerts right now."));
        }
        return items;
    }

    private static int scalarIntSafe(Connection connection, String sql, Object... params) throws SQLException {
        try {
            return scalarInt(connection, sql, params);
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 1146) {
                return 0;
            }
            throw ex;
        }
    }

    private static int scalarInt(Connection connection, String sql, Object... params) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            JdbcHelper.bind(stmt, params);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static BigDecimal scalarDecimal(Connection connection, String sql, Object... params) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            JdbcHelper.bind(stmt, params);
            try (ResultSet rs = stmt.executeQuery()) {
                BigDecimal val = rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
                return val == null ? BigDecimal.ZERO : val;
            }
        }
    }
}
