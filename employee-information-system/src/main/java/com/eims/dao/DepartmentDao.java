package com.eims.dao;

import com.eims.config.ConnectionPool;
import com.eims.model.CoreModels.DepartmentChoice;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Data access for departments, organizational budgets, heads, and deletion guards.
 */
public final class DepartmentDao {
    public TableData listDepartments(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT d.id AS ID, d.code AS Code, d.name AS Department, d.description AS Description, "
                        + "d.location AS Location, d.budget AS Budget, "
                        + "CASE WHEN h.id IS NULL THEN '' ELSE CONCAT(h.firstname, ' ', h.lastname) END AS DepartmentHead, "
                        + "d.head_employee_id AS HeadID, "
                        + "COUNT(CASE WHEN e.deleted_at IS NULL THEN e.id END) AS ActiveEmployees, "
                        + "COALESCE(SUM(CASE WHEN e.deleted_at IS NULL THEN e.salary ELSE 0 END), 0.00) AS MonthlySalaryTotal, "
                        + "d.active AS Active "
                        + "FROM employeeinfo.department d "
                        + "LEFT JOIN employeeinfo.employee h ON h.id = d.head_employee_id "
                        + "LEFT JOIN employeeinfo.hr_profile p ON (p.department_id = d.id OR (p.department_id IS NULL AND p.department = d.name)) "
                        + "LEFT JOIN employeeinfo.employee e ON e.id = p.employee_id "
                        + "GROUP BY d.id, d.code, d.name, d.description, d.location, d.budget, h.id, h.firstname, h.lastname, d.head_employee_id, d.active "
                        + "ORDER BY d.name");
    }

    public List<DepartmentChoice> listChoices(Session session) throws SQLException {
        List<DepartmentChoice> choices = new ArrayList<>();
        try (Connection connection = ConnectionPool.borrow()) {
            JdbcHelper.ensureActive(connection, session, false, false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id, code, name FROM employeeinfo.department WHERE active = TRUE ORDER BY name");
                 ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    choices.add(new DepartmentChoice(rs.getInt(1), rs.getString(2), rs.getString(3)));
                }
            }
        }
        return choices;
    }

    public void saveDepartment(Session session, Integer id, String code, String name, String description,
                               String location, BigDecimal budget, Integer headEmployeeId, boolean active) {
        JdbcHelper.inTransaction(session, connection -> {
            String sql = id == null
                    ? "INSERT INTO employeeinfo.department (code, name, description, location, budget, head_employee_id, active) VALUES (?, ?, ?, ?, ?, ?, ?)"
                    : "UPDATE employeeinfo.department SET code = ?, name = ?, description = ?, location = ?, budget = ?, head_employee_id = ?, active = ? WHERE id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, code);
                statement.setString(2, name);
                statement.setString(3, description == null ? "" : description);
                statement.setString(4, location);
                statement.setBigDecimal(5, budget);
                if (headEmployeeId == null) {
                    statement.setNull(6, Types.INTEGER);
                } else {
                    statement.setInt(6, headEmployeeId);
                }
                statement.setBoolean(7, active);
                if (id != null) {
                    statement.setInt(8, id);
                }
                int changed = statement.executeUpdate();
                if (id != null && changed == 0) {
                    throw new IllegalArgumentException("Department not found.");
                }
                int target = id == null ? 0 : id;
                if (id == null) {
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (keys.next()) {
                            target = keys.getInt(1);
                        }
                    }
                } else {
                    try (PreparedStatement sync = connection.prepareStatement(
                            "UPDATE employeeinfo.hr_profile SET department = ? WHERE department_id = ?")) {
                        sync.setString(1, name);
                        sync.setInt(2, id);
                        sync.executeUpdate();
                    }
                }
                JdbcHelper.audit(connection, session.username(),
                        id == null ? "DEPARTMENT_CREATED" : "DEPARTMENT_UPDATED", "DEPARTMENTS",
                        "department:" + target, "SUCCESS", code + " - " + name);
            }
            return null;
        });
    }

    public void deleteDepartment(Session session, int departmentId) {
        JdbcHelper.inTransaction(session, connection -> {
            String deptName;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT name FROM employeeinfo.department WHERE id = ? FOR UPDATE")) {
                lookup.setInt(1, departmentId);
                try (ResultSet rs = lookup.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Department not found.");
                    }
                    deptName = rs.getString(1);
                }
            }
            try (PreparedStatement deps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM employeeinfo.hr_profile "
                            + "WHERE department_id = ? OR LOWER(TRIM(department)) = LOWER(TRIM(?))")) {
                deps.setInt(1, departmentId);
                deps.setString(2, deptName);
                try (ResultSet rs = deps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) {
                        throw new IllegalArgumentException(
                                "Cannot delete department '" + deptName
                                        + "' while employees or historical profiles belong to it. Reassign them first or mark it inactive.");
                    }
                }
            }
            try (PreparedStatement del = connection.prepareStatement(
                    "DELETE FROM employeeinfo.department WHERE id = ?")) {
                del.setInt(1, departmentId);
                del.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "DEPARTMENT_DELETED", "DEPARTMENTS",
                    "department:" + departmentId, "SUCCESS", deptName);
            return null;
        });
    }
}
