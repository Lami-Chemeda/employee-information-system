package com.eims.service;

import com.eims.dao.DashboardDao;
import com.eims.dao.PayrollDao;
import com.eims.dao.PerformanceAndDocDao;
import com.eims.dao.SettingsAndCommsDao;
import com.eims.model.CoreModels.DashboardMetrics;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.DocumentInput;
import com.eims.model.HrModels.PayrollPolicy;
import com.eims.model.HrModels.PayslipDetail;
import com.eims.model.HrModels.ReviewInput;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Set;

/**
 * Business service for payroll, reviews, documents, notifications, announcements, settings, and audit logs.
 */
public final class PayrollAndTalentService {
    private final PayrollDao payrollDao = new PayrollDao();
    private final PerformanceAndDocDao talentDao = new PerformanceAndDocDao();
    private final DashboardDao dashboardDao = new DashboardDao();
    private final SettingsAndCommsDao settingsCommsDao = new SettingsAndCommsDao();

    public DashboardMetrics dashboard(Session session) throws SQLException {
        return dashboard(session, "ALL");
    }

    public DashboardMetrics dashboard(Session session, String departmentFilter) throws SQLException {
        return dashboardDao.loadDashboard(session, departmentFilter);
    }

    public TableData auditEvents(Session session, String actionFilter, int page, int pageSize) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return dashboardDao.listAuditEvents(session, actionFilter, page, pageSize);
    }

    public TableData auditEvents(Session session, String actionFilter) throws SQLException {
        return auditEvents(session, actionFilter, 0, 200);
    }

    public TableData payrollRuns(Session session) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return payrollDao.listRuns(session);
    }

    public TableData payrollEntries(Session session, int year, int month) throws SQLException {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("Month must be between 1 and 12.");
        }
        return payrollDao.listEntries(session, year, month);
    }

    public int generatePayrollRun(Session session, int year, int month) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new IllegalArgumentException("Enter a valid payroll year and month.");
        }
        return payrollDao.generateRun(session, year, month);
    }

    public void updateDraftPayrollEntry(Session session, long entryId, BigDecimal allowances,
                                        BigDecimal bonuses, BigDecimal otherDeductions, String notes) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (allowances == null || allowances.signum() < 0
                || bonuses == null || bonuses.signum() < 0
                || otherDeductions == null || otherDeductions.signum() < 0) {
            throw new IllegalArgumentException("Allowances, bonuses, and deductions must be non-negative.");
        }
        payrollDao.updateDraftEntry(session, entryId, allowances, bonuses, otherDeductions, notes);
    }

    public void finalizePayrollRun(Session session, int year, int month) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        payrollDao.finalizeRun(session, year, month);
    }

    public PayslipDetail payslip(Session session, long entryId) throws SQLException {
        return payrollDao.getPayslip(session, entryId);
    }

    public TableData reviews(Session session) throws SQLException {
        return talentDao.listReviews(session);
    }

    public void addReview(Session session, ReviewInput input) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR, Role.MANAGER);
        ValidationUtils.validateReview(input);
        if (session.employeeId() != null && session.employeeId() == input.employeeId()
                && session.role() == Role.MANAGER) {
            throw new IllegalArgumentException("Managers cannot submit performance reviews for themselves.");
        }
        talentDao.addReview(session, new ReviewInput(
                input.employeeId(), session.employeeId(), input.reviewPeriod().trim(),
                input.qualityScore(), input.productivityScore(), input.teamworkScore(),
                input.communicationScore(), input.punctualityScore(),
                clean(input.goalsSummary()), clean(input.strengths()),
                clean(input.improvements()), input.reviewedAt()));
    }

    public void acknowledgeReview(Session session, long reviewId) {
        int empId = ValidationUtils.requireLinkedEmployee(session);
        talentDao.acknowledgeReview(session, reviewId, empId);
    }

    public TableData documents(Session session) throws SQLException {
        return talentDao.listDocuments(session);
    }

    public void addDocument(Session session, DocumentInput input) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        ValidationUtils.validateDocument(input);
        talentDao.addDocument(session, new DocumentInput(
                input.employeeId(), input.docType().trim().toUpperCase(java.util.Locale.ROOT),
                input.title().trim(), clean(input.filePath()),
                input.issueDate(), input.expiryDate(), clean(input.notes())));
    }

    public void deleteDocument(Session session, long documentId) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        talentDao.deleteDocument(session, documentId);
    }

    public TableData settings(Session session) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return settingsCommsDao.listSettings(session);
    }

    public void saveSetting(Session session, String key, String value, String description) {
        ValidationUtils.requireRole(session, Role.ADMIN);
        if (key == null || key.isBlank() || value == null || value.isBlank()) {
            throw new IllegalArgumentException("Setting key and value are required.");
        }
        settingsCommsDao.saveSetting(session, key.trim(), value.trim(), clean(description));
    }

    public TableData taxBrackets(Session session) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return settingsCommsDao.listTaxBrackets(session);
    }

    public void saveTaxBracket(Session session, Integer id, BigDecimal minIncome, BigDecimal maxIncome,
                               BigDecimal ratePercent, BigDecimal deductionAmount, boolean active) {
        ValidationUtils.requireRole(session, Role.ADMIN);
        if (minIncome == null || minIncome.signum() < 0
                || (maxIncome != null && maxIncome.compareTo(minIncome) < 0)
                || ratePercent == null || ratePercent.signum() < 0 || ratePercent.compareTo(new BigDecimal("100")) > 0
                || deductionAmount == null || deductionAmount.signum() < 0) {
            throw new IllegalArgumentException("Enter valid tax bracket income bounds, rate (0-100%), and deduction.");
        }
        settingsCommsDao.saveTaxBracket(session, id, minIncome, maxIncome, ratePercent, deductionAmount, active);
    }

    public PayrollPolicy payrollPolicy(Session session) throws SQLException {
        return settingsCommsDao.loadPayrollPolicy(session);
    }

    public TableData notifications(Session session, boolean unreadOnly) throws SQLException {
        return settingsCommsDao.listNotifications(session, unreadOnly);
    }

    public void markNotificationRead(Session session, long notificationId) {
        settingsCommsDao.markNotificationRead(session, notificationId);
    }

    public void markAllNotificationsRead(Session session) {
        settingsCommsDao.markAllNotificationsRead(session);
    }

    public TableData announcements(Session session) throws SQLException {
        return settingsCommsDao.listAnnouncements(session);
    }

    public void publishAnnouncement(Session session, String title, String body, String audienceRole,
                                    LocalDate publishDate, LocalDate expiryDate) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (title == null || title.isBlank() || body == null || body.isBlank()
                || publishDate == null || !Set.of("ALL", "STAFF", "MANAGER", "HR", "ADMIN").contains(audienceRole)
                || (expiryDate != null && expiryDate.isBefore(publishDate))) {
            throw new IllegalArgumentException("Enter valid announcement title, body, audience, and dates.");
        }
        settingsCommsDao.publishAnnouncement(session, title.trim(), body.trim(), audienceRole, publishDate, expiryDate);
    }

    public void deleteAnnouncement(Session session, long id) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        settingsCommsDao.deleteAnnouncement(session, id);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
