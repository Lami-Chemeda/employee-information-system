package com.eims.service;

import com.eims.dao.AttendanceDao;
import com.eims.dao.LeaveDao;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.LeavePolicy;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/**
 * Business service for leave policies, balance ledgers, holidays, requests, attendance, and work shifts.
 */
public final class LeaveAndAttendanceService {
    private final LeaveDao leaveDao = new LeaveDao();
    private final AttendanceDao attendanceDao = new AttendanceDao();

    public List<LeavePolicy> activePolicies(Session session) throws SQLException {
        return leaveDao.listPolicies(session).stream().filter(LeavePolicy::active).toList();
    }

    public TableData policiesTable(Session session) throws SQLException {
        return leaveDao.listPoliciesTable(session);
    }

    public void savePolicy(Session session, String code, String displayName, int annualQuota,
                           int carryForwardMax, boolean paid, boolean requiresDocument, boolean active) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (code == null || code.isBlank() || code.length() > 32
                || displayName == null || displayName.isBlank() || displayName.length() > 60
                || annualQuota < 0 || annualQuota > 365
                || carryForwardMax < 0 || carryForwardMax > 365) {
            throw new IllegalArgumentException("Enter valid leave code, display name, and quotas (0-365).");
        }
        leaveDao.savePolicy(session, code.trim().toUpperCase(java.util.Locale.ROOT),
                displayName.trim(), annualQuota, carryForwardMax, paid, requiresDocument, active);
    }

    public TableData holidays(Session session) throws SQLException {
        return leaveDao.listHolidays(session);
    }

    public void saveHoliday(Session session, LocalDate date, String name) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (date == null || name == null || name.isBlank() || name.length() > 120) {
            throw new IllegalArgumentException("Enter a valid holiday date and name.");
        }
        leaveDao.saveHoliday(session, date, name.trim());
    }

    public void deleteHoliday(Session session, LocalDate date) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        leaveDao.deleteHoliday(session, date);
    }

    public TableData myBalances(Session session, int year) throws SQLException {
        int empId = ValidationUtils.requireLinkedEmployee(session);
        return leaveDao.listBalancesTable(session, empId, year);
    }

    public TableData employeeBalances(Session session, int employeeId, int year) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return leaveDao.listBalancesTable(session, employeeId, year);
    }

    public TableData balanceTransactions(Session session, Integer employeeId) throws SQLException {
        return leaveDao.listBalanceTransactions(session, employeeId);
    }

    public void adjustBalance(Session session, int employeeId, String leaveType, int year,
                              int deltaDays, String txType, String note) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (leaveType == null || leaveType.isBlank() || !Set.of("ACCRUAL", "CARRY_FORWARD", "MANUAL_ADJUSTMENT").contains(txType)
                || deltaDays == 0 || note == null || note.isBlank()) {
            throw new IllegalArgumentException("Leave type, non-zero days, transaction type, and reason note are required.");
        }
        leaveDao.adjustBalance(session, employeeId, leaveType.trim().toUpperCase(java.util.Locale.ROOT),
                year, deltaDays, txType, note.trim());
    }

    public TableData leaveRequests(Session session, String statusFilter) throws SQLException {
        return leaveDao.listRequests(session, statusFilter);
    }

    public void requestLeave(Session session, LocalDate from, LocalDate to, String leaveType, String reason) {
        requestLeave(session, from, to, leaveType, reason, "");
    }

    public void requestLeave(Session session, LocalDate from, LocalDate to,
                             String leaveType, String reason, String attachmentPath) {
        int empId = ValidationUtils.requireLinkedEmployee(session);
        if (from == null || to == null || from.isAfter(to)
                || leaveType == null || leaveType.isBlank() || leaveType.length() > 50
                || reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("Enter a valid date range, leave type, and reason.");
        }
        leaveDao.requestLeave(session, empId, from, to, leaveType.trim(), reason.trim(),
                attachmentPath == null ? "" : attachmentPath.trim());
    }

    public void decideLeave(Session session, int requestId, boolean approve, String note) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR, Role.MANAGER);
        if (note != null && note.length() > 300) {
            throw new IllegalArgumentException("Decision note cannot exceed 300 characters.");
        }
        leaveDao.decideLeave(session, requestId, approve, note == null ? "" : note.trim());
    }

    public void cancelLeave(Session session, int requestId) {
        int empId = ValidationUtils.requireLinkedEmployee(session);
        leaveDao.cancelLeave(session, requestId, empId);
    }

    public TableData attendance(Session session, LocalDate from, LocalDate to) throws SQLException {
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Invalid attendance date range.");
        }
        return attendanceDao.listAttendance(session, from, to);
    }

    public TableData monthlyAttendanceSummary(Session session, int year, int month) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("Month must be between 1 and 12.");
        }
        return attendanceDao.monthlySummary(session, year, month);
    }

    public TableData shifts(Session session) throws SQLException {
        return attendanceDao.listShifts(session);
    }

    public void updateShift(Session session, int id, String name, String startTime, String endTime,
                            int graceMinutes, int breakMinutes, int standardMinutes, boolean overnight) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        LocalTime start = LocalTime.parse(startTime.trim());
        LocalTime end = LocalTime.parse(endTime.trim());
        if (name == null || name.isBlank() || (!overnight && !end.isAfter(start))
                || graceMinutes < 0 || graceMinutes > 120
                || breakMinutes < 0 || breakMinutes > 240
                || standardMinutes < 60 || standardMinutes > 960) {
            throw new IllegalArgumentException("Enter valid shift times, grace (0-120), break (0-240), and standard minutes.");
        }
        attendanceDao.saveShift(session, id, name.trim(), start.toString(), end.toString(),
                graceMinutes, breakMinutes, standardMinutes, overnight);
    }

    public void checkIn(Session session) {
        attendanceDao.checkIn(session, ValidationUtils.requireLinkedEmployee(session));
    }

    public void checkOut(Session session) {
        attendanceDao.checkOut(session, ValidationUtils.requireLinkedEmployee(session));
    }

    public int flagMissedCheckouts(Session session) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return attendanceDao.flagMissedCheckouts(session);
    }

    public void correctAttendance(Session session, int id, LocalDateTime checkIn, LocalDateTime checkOut, String notes) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (checkIn == null) {
            throw new IllegalArgumentException("Check-in timestamp is required.");
        }
        if (checkOut != null && checkOut.isBefore(checkIn)) {
            throw new IllegalArgumentException("Check-out cannot be before check-in.");
        }
        attendanceDao.correctAttendance(session, id, checkIn, checkOut, notes == null ? "" : notes.trim());
    }
}
