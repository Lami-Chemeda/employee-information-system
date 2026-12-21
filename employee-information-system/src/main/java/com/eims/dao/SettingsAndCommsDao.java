package com.eims.dao;

import com.eims.config.ConnectionPool;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.PayrollPolicy;
import com.eims.model.HrModels.TaxBracket;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data access for system settings, configurable Ethiopian tax/pension rules, notifications, and announcements.
 */
public final class SettingsAndCommsDao {
    public TableData listSettings(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT setting_key AS SettingKey, setting_value AS Value, description AS Description, "
                        + "updated_by AS UpdatedBy, updated_at AS UpdatedAt "
                        + "FROM employeeinfo.system_setting ORDER BY setting_key");
    }

    public void saveSetting(Session session, String key, String value, String description) {
        JdbcHelper.inTransaction(session, connection -> {
            String previous = "";
            try (PreparedStatement prev = connection.prepareStatement(
                    "SELECT setting_value FROM employeeinfo.system_setting WHERE setting_key = ?")) {
                prev.setString(1, key);
                try (ResultSet rs = prev.executeQuery()) {
                    if (rs.next()) {
                        previous = rs.getString(1);
                    }
                }
            }
            try (PreparedStatement stmt = connection.prepareStatement(
                    "INSERT INTO employeeinfo.system_setting (setting_key, setting_value, description, updated_by) "
                            + "VALUES (?, ?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value), "
                            + "description = IF(VALUES(description) = '', description, VALUES(description)), "
                            + "updated_by = VALUES(updated_by)")) {
                stmt.setString(1, key);
                stmt.setString(2, value);
                stmt.setString(3, description == null ? "" : description);
                stmt.setString(4, session.username());
                stmt.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "SETTING_UPDATED", "SETTINGS",
                    key, "SUCCESS", previous + " -> " + value);
            return null;
        });
    }

    public TableData listTaxBrackets(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT id AS ID, min_income AS MinIncome, max_income AS MaxIncome, "
                        + "rate_percent AS RatePercent, deduction_amount AS DeductionAmount, active AS Active "
                        + "FROM employeeinfo.tax_bracket ORDER BY min_income");
    }

    public void saveTaxBracket(Session session, Integer id, BigDecimal minIncome, BigDecimal maxIncome,
                               BigDecimal ratePercent, BigDecimal deductionAmount, boolean active) {
        JdbcHelper.inTransaction(session, connection -> {
            String sql = id == null
                    ? "INSERT INTO employeeinfo.tax_bracket (min_income, max_income, rate_percent, deduction_amount, active) VALUES (?, ?, ?, ?, ?)"
                    : "UPDATE employeeinfo.tax_bracket SET min_income = ?, max_income = ?, rate_percent = ?, deduction_amount = ?, active = ? WHERE id = ?";
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                stmt.setBigDecimal(1, minIncome);
                if (maxIncome == null) {
                    stmt.setNull(2, Types.DECIMAL);
                } else {
                    stmt.setBigDecimal(2, maxIncome);
                }
                stmt.setBigDecimal(3, ratePercent);
                stmt.setBigDecimal(4, deductionAmount);
                stmt.setBoolean(5, active);
                if (id != null) {
                    stmt.setInt(6, id);
                }
                stmt.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "TAX_BRACKET_SAVED", "SETTINGS",
                    "tax_bracket:" + (id == null ? "new" : id), "SUCCESS",
                    minIncome + ".." + maxIncome + " @ " + ratePercent + "%");
            return null;
        });
    }

    public PayrollPolicy loadPayrollPolicy(Connection connection) throws SQLException {
        Map<String, String> settings = new LinkedHashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT setting_key, setting_value FROM employeeinfo.system_setting");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                settings.put(rs.getString(1), rs.getString(2));
            }
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 1146) {
                return PayrollDao.defaultPolicy();
            }
            throw ex;
        }
        List<TaxBracket> brackets = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT id, min_income, max_income, rate_percent, deduction_amount, active "
                        + "FROM employeeinfo.tax_bracket WHERE active = TRUE ORDER BY min_income");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                brackets.add(new TaxBracket(
                        rs.getInt(1), rs.getBigDecimal(2), rs.getBigDecimal(3),
                        rs.getBigDecimal(4), rs.getBigDecimal(5), rs.getBoolean(6)));
            }
        } catch (SQLException ex) {
            if (ex.getErrorCode() != 1146) {
                throw ex;
            }
        }
        return new PayrollPolicy(
                settings.getOrDefault("organization_name", "Employee Information System"),
                settings.getOrDefault("currency_symbol", "ETB"),
                new BigDecimal(settings.getOrDefault("working_days_per_month", "22")),
                new BigDecimal(settings.getOrDefault("monthly_hours", "160")),
                new BigDecimal(settings.getOrDefault("overtime_multiplier", "1.50")),
                new BigDecimal(settings.getOrDefault("employee_pension_rate", "7.00")),
                new BigDecimal(settings.getOrDefault("employer_pension_rate", "11.00")),
                brackets);
    }

    public PayrollPolicy loadPayrollPolicy(Session session) throws SQLException {
        try (Connection connection = ConnectionPool.borrow()) {
            JdbcHelper.ensureActive(connection, session, false, false);
            return loadPayrollPolicy(connection);
        }
    }

    public TableData listNotifications(Session session, boolean unreadOnly) throws SQLException {
        String filter = unreadOnly ? "AND is_read = FALSE " : "";
        return JdbcHelper.read(session,
                "SELECT id AS ID, category AS Category, title AS Title, message AS Message, "
                        + "target_view AS Module, CASE WHEN is_read THEN 'READ' ELSE 'UNREAD' END AS Status, "
                        + "created_at AS CreatedAt "
                        + "FROM employeeinfo.notification WHERE recipient_username = ? " + filter
                        + "ORDER BY is_read ASC, id DESC LIMIT 200",
                session.username());
    }

    public void markNotificationRead(Session session, long notificationId) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "UPDATE employeeinfo.notification SET is_read = TRUE WHERE id = ? AND recipient_username = ?")) {
                stmt.setLong(1, notificationId);
                stmt.setString(2, session.username());
                if (stmt.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Notification not found.");
                }
            }
            return null;
        });
    }

    public void markAllNotificationsRead(Session session) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "UPDATE employeeinfo.notification SET is_read = TRUE WHERE recipient_username = ? AND is_read = FALSE")) {
                stmt.setString(1, session.username());
                stmt.executeUpdate();
            }
            return null;
        });
    }

    public TableData listAnnouncements(Session session) throws SQLException {
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            return JdbcHelper.read(session,
                    "SELECT id AS ID, title AS Title, body AS Announcement, audience_role AS Audience, "
                            + "publish_date AS PublishDate, expiry_date AS ExpiryDate, "
                            + "CASE WHEN expiry_date IS NOT NULL AND expiry_date < CURRENT_DATE THEN 'EXPIRED' ELSE 'ACTIVE' END AS Status, "
                            + "created_by AS PublishedBy "
                            + "FROM employeeinfo.announcement ORDER BY publish_date DESC, id DESC");
        }
        return JdbcHelper.read(session,
                "SELECT id AS ID, title AS Title, body AS Announcement, audience_role AS Audience, "
                        + "publish_date AS PublishDate, expiry_date AS ExpiryDate, created_by AS PublishedBy "
                        + "FROM employeeinfo.announcement "
                        + "WHERE publish_date <= CURRENT_DATE "
                        + "AND (expiry_date IS NULL OR expiry_date >= CURRENT_DATE) "
                        + "AND (audience_role = 'ALL' OR audience_role = ?) "
                        + "ORDER BY publish_date DESC, id DESC",
                session.role().name());
    }

    public void publishAnnouncement(Session session, String title, String body, String audienceRole,
                                    LocalDate publishDate, LocalDate expiryDate) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "INSERT INTO employeeinfo.announcement (title, body, audience_role, publish_date, expiry_date, created_by) "
                            + "VALUES (?, ?, ?, ?, ?, ?)")) {
                stmt.setString(1, title);
                stmt.setString(2, body);
                stmt.setString(3, audienceRole);
                stmt.setDate(4, Date.valueOf(publishDate));
                if (expiryDate == null) {
                    stmt.setNull(5, Types.DATE);
                } else {
                    stmt.setDate(5, Date.valueOf(expiryDate));
                }
                stmt.setString(6, session.username());
                stmt.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "ANNOUNCEMENT_PUBLISHED", "ANNOUNCEMENTS",
                    audienceRole, "SUCCESS", title);
            return null;
        });
    }

    public void deleteAnnouncement(Session session, long id) {
        JdbcHelper.inTransaction(session, connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "DELETE FROM employeeinfo.announcement WHERE id = ?")) {
                stmt.setLong(1, id);
                if (stmt.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Announcement not found.");
                }
            }
            JdbcHelper.audit(connection, session.username(), "ANNOUNCEMENT_DELETED", "ANNOUNCEMENTS",
                    "announcement:" + id, "SUCCESS", "");
            return null;
        });
    }
}
