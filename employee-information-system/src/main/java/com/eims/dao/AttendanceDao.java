package com.eims.dao;

import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.WorkShift;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Data access and shift calculation (including break duration, overnight shifts, and missed check-outs).
 */
public final class AttendanceDao {
    public record ShiftEvaluation(int workedMinutes, int lateMinutes, int overtimeMinutes, String status) {
    }

    public static ShiftEvaluation evaluate(LocalDateTime checkIn, LocalDateTime checkOut,
                                           LocalTime shiftStart, int graceMinutes, int standardMinutes) {
        return evaluate(checkIn, checkOut, shiftStart, graceMinutes, 0, standardMinutes);
    }

    public static ShiftEvaluation evaluate(LocalDateTime checkIn, LocalDateTime checkOut,
                                           LocalTime shiftStart, int graceMinutes,
                                           int breakMinutes, int standardMinutes) {
        LocalTime actualStart = checkIn.toLocalTime();
        LocalTime graceDeadline = shiftStart.plusMinutes(Math.max(0, graceMinutes));
        int lateMinutes = actualStart.isAfter(graceDeadline)
                ? (int) Duration.between(shiftStart, actualStart).toMinutes()
                : 0;
        String status = lateMinutes > 0 ? "LATE" : "PRESENT";
        int workedMinutes = 0;
        int overtimeMinutes = 0;
        if (checkOut != null) {
            int rawMinutes = (int) Math.max(0, Duration.between(checkIn, checkOut).toMinutes());
            int appliedBreak = rawMinutes > (standardMinutes / 2 + Math.max(0, breakMinutes))
                    ? Math.max(0, breakMinutes)
                    : 0;
            workedMinutes = Math.max(0, rawMinutes - appliedBreak);
            overtimeMinutes = Math.max(0, workedMinutes - standardMinutes);
            if (workedMinutes < standardMinutes / 2) {
                status = "HALF_DAY";
            }
        }
        return new ShiftEvaluation(workedMinutes, lateMinutes, overtimeMinutes, status);
    }

    public TableData listAttendance(Session session, LocalDate from, LocalDate to) throws SQLException {
        String select = "SELECT a.id AS ID, a.employee_id AS EmployeeID, "
                + "CONCAT(e.firstname, ' ', e.lastname) AS Employee, "
                + "a.work_date AS WorkDate, a.check_in AS CheckIn, a.check_out AS CheckOut, "
                + "ROUND(a.worked_minutes / 60.0, 2) AS WorkedHours, "
                + "a.late_minutes AS LateMin, a.overtime_minutes AS OvertimeMin, "
                + "a.status AS Status, a.notes AS Notes "
                + "FROM employeeinfo.attendance a "
                + "JOIN employeeinfo.employee e ON e.id = a.employee_id ";
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            return JdbcHelper.read(session,
                    select + "WHERE a.work_date BETWEEN ? AND ? ORDER BY a.work_date DESC, a.id DESC LIMIT 1000",
                    Date.valueOf(from), Date.valueOf(to));
        }
        return JdbcHelper.read(session,
                select + "WHERE a.employee_id = ? AND a.work_date BETWEEN ? AND ? ORDER BY a.work_date DESC",
                session.employeeId(), Date.valueOf(from), Date.valueOf(to));
    }

    public TableData monthlySummary(Session session, int year, int month) throws SQLException {
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());
        return JdbcHelper.read(session,
                "SELECT e.id AS EmployeeID, COALESCE(e.employee_code, CONCAT('EMP-', LPAD(e.id, 4, '0'))) AS Code, "
                        + "CONCAT(e.firstname, ' ', e.lastname) AS Employee, "
                        + "COALESCE(d.name, p.department, 'Unassigned') AS Department, "
                        + "COUNT(a.id) AS DaysLogged, "
                        + "SUM(CASE WHEN a.late_minutes > 0 THEN 1 ELSE 0 END) AS LateDays, "
                        + "SUM(CASE WHEN a.status = 'MISSED_CHECKOUT' THEN 1 ELSE 0 END) AS MissedCheckouts, "
                        + "ROUND(COALESCE(SUM(a.worked_minutes), 0) / 60.0, 2) AS TotalWorkedHours, "
                        + "ROUND(COALESCE(SUM(a.overtime_minutes), 0) / 60.0, 2) AS TotalOvertimeHours "
                        + "FROM employeeinfo.employee e "
                        + "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = e.id "
                        + "LEFT JOIN employeeinfo.department d ON d.id = p.department_id "
                        + "LEFT JOIN employeeinfo.attendance a ON a.employee_id = e.id AND a.work_date BETWEEN ? AND ? "
                        + "WHERE e.deleted_at IS NULL "
                        + "GROUP BY e.id, e.employee_code, e.firstname, e.lastname, d.name, p.department "
                        + "ORDER BY e.id",
                Date.valueOf(start), Date.valueOf(end));
    }

    public TableData listShifts(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT id AS ID, name AS ShiftName, start_time AS StartTime, end_time AS EndTime, "
                        + "grace_minutes AS GraceMinutes, break_minutes AS BreakMinutes, "
                        + "standard_minutes AS StandardMinutes, overnight AS Overnight "
                        + "FROM employeeinfo.work_shift ORDER BY id");
    }

    public void saveShift(Session session, int id, String name, String startTime, String endTime,
                          int graceMinutes, int breakMinutes, int standardMinutes, boolean overnight) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "UPDATE employeeinfo.work_shift SET name = ?, start_time = ?, end_time = ?, "
                            + "grace_minutes = ?, break_minutes = ?, standard_minutes = ?, overnight = ? WHERE id = ?")) {
                stmt.setString(1, name);
                stmt.setString(2, startTime);
                stmt.setString(3, endTime);
                stmt.setInt(4, graceMinutes);
                stmt.setInt(5, breakMinutes);
                stmt.setInt(6, standardMinutes);
                stmt.setBoolean(7, overnight);
                stmt.setInt(8, id);
                if (stmt.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Work shift not found.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "WORK_SHIFT_UPDATED", "ATTENDANCE",
                    "shift:" + id, "SUCCESS", name + " " + startTime + "-" + endTime);
            return null;
        });
    }

    public void checkIn(Session session, int employeeId) {
        JdbcHelper.inTransaction(session, connection -> {
            WorkShift shift = loadDefaultShift(connection);
            LocalDateTime now;
            try (PreparedStatement nowStmt = connection.prepareStatement("SELECT CURRENT_TIMESTAMP");
                 ResultSet rs = nowStmt.executeQuery()) {
                rs.next();
                now = rs.getTimestamp(1).toLocalDateTime();
            }
            ShiftEvaluation eval = evaluate(now, null, LocalTime.parse(shift.startTime()),
                    shift.graceMinutes(), shift.breakMinutes(), shift.standardMinutes());
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO employeeinfo.attendance (employee_id, work_date, check_in, late_minutes, status) "
                            + "VALUES (?, CURRENT_DATE, CURRENT_TIMESTAMP, ?, ?)")) {
                statement.setInt(1, employeeId);
                statement.setInt(2, eval.lateMinutes());
                statement.setString(3, eval.status());
                statement.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "CHECK_IN", "ATTENDANCE",
                    "employee:" + employeeId, "SUCCESS", eval.status());
            return null;
        });
    }

    public void checkOut(Session session, int employeeId) {
        JdbcHelper.inTransaction(session, connection -> {
            WorkShift shift = loadDefaultShift(connection);
            int recordId;
            LocalDateTime checkInTime;
            LocalDateTime now;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT id, check_in, CURRENT_TIMESTAMP FROM employeeinfo.attendance "
                            + "WHERE employee_id = ? AND work_date = CURRENT_DATE AND check_out IS NULL FOR UPDATE")) {
                lookup.setInt(1, employeeId);
                try (ResultSet rs = lookup.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("There is no open check-in for today.");
                    }
                    recordId = rs.getInt(1);
                    checkInTime = rs.getTimestamp(2).toLocalDateTime();
                    now = rs.getTimestamp(3).toLocalDateTime();
                }
            }
            ShiftEvaluation eval = evaluate(checkInTime, now, LocalTime.parse(shift.startTime()),
                    shift.graceMinutes(), shift.breakMinutes(), shift.standardMinutes());
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE employeeinfo.attendance SET check_out = ?, worked_minutes = ?, "
                            + "overtime_minutes = ?, late_minutes = ?, status = ? WHERE id = ?")) {
                statement.setTimestamp(1, Timestamp.valueOf(now));
                statement.setInt(2, eval.workedMinutes());
                statement.setInt(3, eval.overtimeMinutes());
                statement.setInt(4, eval.lateMinutes());
                statement.setString(5, eval.status());
                statement.setInt(6, recordId);
                statement.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "CHECK_OUT", "ATTENDANCE",
                    "employee:" + employeeId, "SUCCESS", "worked=" + eval.workedMinutes() + "m");
            return null;
        });
    }

    public int flagMissedCheckouts(Session session) {
        return JdbcHelper.inTransaction(session, connection -> {
            int updated;
            try (PreparedStatement stmt = connection.prepareStatement(
                    "UPDATE employeeinfo.attendance SET status = 'MISSED_CHECKOUT' "
                            + "WHERE work_date < CURRENT_DATE AND check_out IS NULL AND status <> 'MISSED_CHECKOUT'")) {
                updated = stmt.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "ATTENDANCE_MISSED_FLAGGED", "ATTENDANCE",
                    "batch", "SUCCESS", "flagged=" + updated);
            return updated;
        });
    }

    public void correctAttendance(Session session, int id, LocalDateTime checkIn, LocalDateTime checkOut, String notes) {
        if (notes == null || notes.isBlank()) {
            throw new IllegalArgumentException("A correction reason is required when editing attendance.");
        }
        JdbcHelper.inTransaction(session, connection -> {
            WorkShift shift = loadDefaultShift(connection);
            ShiftEvaluation eval = evaluate(checkIn, checkOut, LocalTime.parse(shift.startTime()),
                    shift.graceMinutes(), shift.breakMinutes(), shift.standardMinutes());
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE employeeinfo.attendance SET work_date = ?, check_in = ?, check_out = ?, "
                            + "worked_minutes = ?, overtime_minutes = ?, late_minutes = ?, status = ?, notes = ? "
                            + "WHERE id = ?")) {
                statement.setDate(1, Date.valueOf(checkIn.toLocalDate()));
                statement.setTimestamp(2, Timestamp.valueOf(checkIn));
                if (checkOut == null) {
                    statement.setNull(3, Types.TIMESTAMP);
                } else {
                    statement.setTimestamp(3, Timestamp.valueOf(checkOut));
                }
                statement.setInt(4, eval.workedMinutes());
                statement.setInt(5, eval.overtimeMinutes());
                statement.setInt(6, eval.lateMinutes());
                statement.setString(7, eval.status());
                statement.setString(8, notes);
                statement.setInt(9, id);
                if (statement.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Attendance record was not found.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "ATTENDANCE_CORRECTED", "ATTENDANCE",
                    "attendance:" + id, "SUCCESS", notes);
            return null;
        });
    }

    private static WorkShift loadDefaultShift(Connection connection) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT id, name, TIME_FORMAT(start_time, '%H:%i:%s'), TIME_FORMAT(end_time, '%H:%i:%s'), "
                        + "grace_minutes, break_minutes, standard_minutes, overnight "
                        + "FROM employeeinfo.work_shift ORDER BY id LIMIT 1");
             ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) {
                return new WorkShift(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getInt(5), rs.getInt(6), rs.getInt(7), rs.getBoolean(8));
            }
        }
        return new WorkShift(1, "Standard Day", "09:00:00", "17:00:00", 15, 60, 480, false);
    }
}
