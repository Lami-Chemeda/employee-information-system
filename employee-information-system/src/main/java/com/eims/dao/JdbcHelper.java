package com.eims.dao;

import com.eims.config.ConnectionPool;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Shared JDBC query, transaction, session-validation, notification, and enriched audit-logging helper.
 */
public final class JdbcHelper {
    private JdbcHelper() {
    }

    @FunctionalInterface
    public interface SqlTransaction<T> {
        T run(Connection connection) throws Exception;
    }

    public static void ensureActive(Connection connection, Session session, boolean allowPasswordChange, boolean lockRow)
            throws SQLException {
        String sql = "SELECT role, employee_id, active, must_change_password FROM employeeinfo.hr_user WHERE username = ?"
                + (lockRow ? " FOR UPDATE" : "");
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, session.username());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalArgumentException("Account is no longer available.");
                }
                String role = result.getString(1);
                int empId = result.getInt(2);
                Integer linked = result.wasNull() ? null : empId;
                boolean active = result.getBoolean(3);
                boolean mustChange = result.getBoolean(4);
                if (!active || !role.equals(session.role().name())
                        || !Objects.equals(linked, session.employeeId())) {
                    throw new IllegalArgumentException("Your account permissions changed. Please sign in again.");
                }
                if (!allowPasswordChange && mustChange) {
                    throw new IllegalArgumentException("Change your temporary password before continuing.");
                }
            }
        }
    }

    public static void audit(Connection connection, String actor, String action, String target) throws SQLException {
        audit(connection, actor, action, "GENERAL", target, "SUCCESS", "");
    }

    public static void audit(Connection connection, String actor, String action, String module,
                             String target, String outcome, String details) throws SQLException {
        String safeDetails = details == null ? "" : (details.length() > 500 ? details.substring(0, 500) : details);
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO employeeinfo.audit_event (actor, action, module, target, outcome, details) "
                        + "VALUES (?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, actor);
            statement.setString(2, action);
            statement.setString(3, module);
            statement.setString(4, target);
            statement.setString(5, outcome);
            statement.setString(6, safeDetails);
            statement.executeUpdate();
        }
    }

    public static void notifyUser(Connection connection, String username, String category,
                                  String title, String message, String targetView) {
        if (username == null || username.isBlank()) {
            return;
        }
        try (PreparedStatement stmt = connection.prepareStatement(
                "INSERT INTO employeeinfo.notification (recipient_username, category, title, message, target_view) "
                        + "VALUES (?, ?, ?, ?, ?)")) {
            stmt.setString(1, username);
            stmt.setString(2, category);
            stmt.setString(3, truncate(title, 140));
            stmt.setString(4, truncate(message, 400));
            stmt.setString(5, targetView);
            stmt.executeUpdate();
        } catch (SQLException ignored) {
            // Keep core workflows resilient if notification table is not yet upgraded.
        }
    }

    public static void notifyEmployee(Connection connection, int employeeId, String category,
                                      String title, String message, String targetView) {
        try (PreparedStatement lookup = connection.prepareStatement(
                "SELECT username FROM employeeinfo.hr_user WHERE employee_id = ? AND active = TRUE")) {
            lookup.setInt(1, employeeId);
            try (ResultSet rs = lookup.executeQuery()) {
                if (rs.next()) {
                    notifyUser(connection, rs.getString(1), category, title, message, targetView);
                }
            }
        } catch (SQLException ignored) {
            // Ignore when employee has no active user account yet.
        }
    }

    public static void notifyRole(Connection connection, String role, String category,
                                  String title, String message, String targetView) {
        try (PreparedStatement lookup = connection.prepareStatement(
                "SELECT username FROM employeeinfo.hr_user WHERE role = ? AND active = TRUE")) {
            lookup.setString(1, role);
            try (ResultSet rs = lookup.executeQuery()) {
                while (rs.next()) {
                    notifyUser(connection, rs.getString(1), category, title, message, targetView);
                }
            }
        } catch (SQLException ignored) {
            // Ignore if table unavailable.
        }
    }

    public static TableData query(Connection connection, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                ResultSetMetaData meta = result.getMetaData();
                int count = meta.getColumnCount();
                String[] columns = new String[count];
                for (int i = 0; i < count; i++) {
                    columns[i] = meta.getColumnLabel(i + 1);
                }
                List<Object[]> rows = new ArrayList<>();
                while (result.next()) {
                    Object[] row = new Object[count];
                    for (int i = 0; i < count; i++) {
                        row[i] = result.getObject(i + 1);
                    }
                    rows.add(row);
                }
                return new TableData(columns, rows);
            }
        }
    }

    public static TableData read(Session session, String sql, Object... parameters) throws SQLException {
        try (Connection connection = ConnectionPool.borrow()) {
            ensureActive(connection, session, false, false);
            return query(connection, sql, parameters);
        }
    }

    public static <T> T inTransaction(Session session, SqlTransaction<T> work) {
        return inTransaction(session, false, work);
    }

    public static <T> T inTransaction(Session session, boolean allowPasswordChange, SqlTransaction<T> work) {
        try (Connection connection = ConnectionPool.borrow()) {
            connection.setAutoCommit(false);
            try {
                ensureActive(connection, session, allowPasswordChange, true);
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (Exception ex) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw new DataAccessException(ex.getMessage(), ex);
            }
        } catch (SQLException ex) {
            throw new DataAccessException(ex.getMessage(), ex);
        }
    }

    public static void bind(PreparedStatement statement, Object... parameters) throws SQLException {
        for (int i = 0; i < parameters.length; i++) {
            statement.setObject(i + 1, parameters[i]);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    public static final class DataAccessException extends RuntimeException {
        public DataAccessException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
