package com.eims.dao;

import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.DocumentInput;
import com.eims.model.HrModels.ReviewInput;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Data access for structured performance reviews and employee documents.
 */
public final class PerformanceAndDocDao {
    public TableData listReviews(Session session) throws SQLException {
        String base = "SELECT pr.id AS ID, pr.employee_id AS EmployeeID, "
                + "CONCAT(e.firstname, ' ', e.lastname) AS Employee, "
                + "pr.review_period AS Period, pr.rating AS OverallRating, "
                + "pr.quality_score AS Quality, pr.productivity_score AS Productivity, "
                + "pr.teamwork_score AS Teamwork, pr.communication_score AS Communication, "
                + "pr.punctuality_score AS Punctuality, "
                + "pr.goals_summary AS Goals, pr.strengths AS Strengths, "
                + "pr.improvements AS Improvements, pr.status AS Status, "
                + "pr.reviewed_by AS ReviewedBy, pr.reviewed_at AS ReviewedAt "
                + "FROM employeeinfo.performance_review pr "
                + "JOIN employeeinfo.employee e ON e.id = pr.employee_id ";
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            return JdbcHelper.read(session, base + "ORDER BY pr.reviewed_at DESC, pr.id DESC");
        }
        int empId = session.employeeId();
        if (session.hasRole(Role.MANAGER)) {
            return JdbcHelper.read(session,
                    base + "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = pr.employee_id "
                            + "WHERE pr.employee_id = ? OR p.manager_id = ? ORDER BY pr.reviewed_at DESC, pr.id DESC",
                    empId, empId);
        }
        return JdbcHelper.read(session, base + "WHERE pr.employee_id = ? ORDER BY pr.reviewed_at DESC, pr.id DESC", empId);
    }

    public void addReview(Session session, ReviewInput input) {
        int overall = input.averageRating();
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "INSERT INTO employeeinfo.performance_review "
                            + "(employee_id, reviewer_employee_id, review_period, rating, "
                            + "quality_score, productivity_score, teamwork_score, communication_score, punctuality_score, "
                            + "goals_summary, strengths, improvements, status, reviewed_by, reviewed_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'SUBMITTED', ?, ?)")) {
                stmt.setInt(1, input.employeeId());
                if (input.reviewerEmployeeId() == null) {
                    stmt.setNull(2, Types.INTEGER);
                } else {
                    stmt.setInt(2, input.reviewerEmployeeId());
                }
                stmt.setString(3, input.reviewPeriod());
                stmt.setInt(4, overall);
                stmt.setInt(5, input.qualityScore());
                stmt.setInt(6, input.productivityScore());
                stmt.setInt(7, input.teamworkScore());
                stmt.setInt(8, input.communicationScore());
                stmt.setInt(9, input.punctualityScore());
                stmt.setString(10, input.goalsSummary());
                stmt.setString(11, input.strengths());
                stmt.setString(12, input.improvements());
                stmt.setString(13, session.username());
                stmt.setDate(14, Date.valueOf(input.reviewedAt()));
                stmt.executeUpdate();
            }
            JdbcHelper.notifyEmployee(connection, input.employeeId(), "ACTION", "New performance review",
                    "Performance review for " + input.reviewPeriod() + " was submitted for your acknowledgement.",
                    "Performance Reviews");
            JdbcHelper.audit(connection, session.username(), "PERFORMANCE_REVIEW_ADDED", "PERFORMANCE",
                    "employee:" + input.employeeId(), "SUCCESS",
                    input.reviewPeriod() + " rating=" + overall + "/5");
            return null;
        });
    }

    public void acknowledgeReview(Session session, long reviewId, int employeeId) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "UPDATE employeeinfo.performance_review SET status = 'ACKNOWLEDGED' "
                            + "WHERE id = ? AND employee_id = ? AND status = 'SUBMITTED'")) {
                stmt.setLong(1, reviewId);
                stmt.setInt(2, employeeId);
                if (stmt.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Review is not available for acknowledgement.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "PERFORMANCE_REVIEW_ACK", "PERFORMANCE",
                    "review:" + reviewId, "SUCCESS", "Receipt acknowledged");
            return null;
        });
    }

    public TableData listDocuments(Session session) throws SQLException {
        String base = "SELECT d.id AS ID, d.employee_id AS EmployeeID, "
                + "CONCAT(e.firstname, ' ', e.lastname) AS Employee, "
                + "d.doc_type AS Type, d.title AS Title, d.file_path AS FilePath, "
                + "d.issue_date AS IssueDate, d.expiry_date AS ExpiryDate, "
                + "CASE WHEN d.expiry_date IS NOT NULL AND d.expiry_date < CURRENT_DATE THEN 'EXPIRED' "
                + "WHEN d.expiry_date IS NOT NULL AND d.expiry_date <= DATE_ADD(CURRENT_DATE, INTERVAL 30 DAY) THEN 'EXPIRING_SOON' "
                + "ELSE 'VALID' END AS DocStatus, "
                + "d.notes AS Notes, d.uploaded_by AS UploadedBy "
                + "FROM employeeinfo.employee_document d "
                + "JOIN employeeinfo.employee e ON e.id = d.employee_id ";
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            return JdbcHelper.read(session, base + "ORDER BY d.id DESC");
        }
        return JdbcHelper.read(session, base + "WHERE d.employee_id = ? ORDER BY d.id DESC", session.employeeId());
    }

    public void addDocument(Session session, DocumentInput input) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "INSERT INTO employeeinfo.employee_document "
                            + "(employee_id, doc_type, title, file_path, issue_date, expiry_date, notes, uploaded_by) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                stmt.setInt(1, input.employeeId());
                stmt.setString(2, input.docType());
                stmt.setString(3, input.title());
                stmt.setString(4, input.filePath());
                if (input.issueDate() == null) {
                    stmt.setNull(5, Types.DATE);
                } else {
                    stmt.setDate(5, Date.valueOf(input.issueDate()));
                }
                if (input.expiryDate() == null) {
                    stmt.setNull(6, Types.DATE);
                } else {
                    stmt.setDate(6, Date.valueOf(input.expiryDate()));
                }
                stmt.setString(7, input.notes());
                stmt.setString(8, session.username());
                stmt.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "DOCUMENT_ADDED", "DOCUMENTS",
                    "employee:" + input.employeeId(), "SUCCESS", input.docType() + ": " + input.title());
            return null;
        });
    }

    public void deleteDocument(Session session, long documentId) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "DELETE FROM employeeinfo.employee_document WHERE id = ?")) {
                stmt.setLong(1, documentId);
                if (stmt.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Document not found.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "DOCUMENT_DELETED", "DOCUMENTS",
                    "document:" + documentId, "SUCCESS", "");
            return null;
        });
    }
}
