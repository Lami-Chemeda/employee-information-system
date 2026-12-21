package com.eims.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Inspects schema readiness at startup so users get clear guidance if v2 migrations have not been applied.
 */
public final class SchemaInspector {
    private static final Set<String> REQUIRED_V2_TABLES = Set.of(
            "department", "leave_type_policy", "holiday", "work_shift",
            "salary_history", "payroll_run", "payroll_entry",
            "performance_review", "employee_document", "account_request",
            "leave_balance_tx", "system_setting", "tax_bracket", "notification", "announcement"
    );

    private SchemaInspector() {
    }

    public record SchemaStatus(boolean v2Ready, List<String> missingTables) {
    }

    public static SchemaStatus inspect() throws SQLException {
        List<String> missing = new ArrayList<>(REQUIRED_V2_TABLES);
        try (Connection connection = ConnectionPool.borrow();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()")) {
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    missing.remove(rs.getString(1).toLowerCase(java.util.Locale.ROOT));
                }
            }
        }
        missing.sort(String::compareTo);
        return new SchemaStatus(missing.isEmpty(), List.copyOf(missing));
    }
}
