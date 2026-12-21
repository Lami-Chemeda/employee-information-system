package com.eims.dao;

import com.eims.config.ConnectionPool;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.PayrollCalculation;
import com.eims.model.HrModels.PayrollPolicy;
import com.eims.model.HrModels.PayslipDetail;
import com.eims.model.HrModels.TaxBracket;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Data access and policy-driven payroll computation engine (configurable tax brackets, pension, and effective-dated salary).
 */
public final class PayrollDao {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final List<TaxBracket> DEFAULT_BRACKETS = List.of(
            new TaxBracket(1, new BigDecimal("0.00"), new BigDecimal("600.00"), new BigDecimal("0.00"), new BigDecimal("0.00"), true),
            new TaxBracket(2, new BigDecimal("600.01"), new BigDecimal("1650.00"), new BigDecimal("10.00"), new BigDecimal("60.00"), true),
            new TaxBracket(3, new BigDecimal("1650.01"), new BigDecimal("3200.00"), new BigDecimal("15.00"), new BigDecimal("142.50"), true),
            new TaxBracket(4, new BigDecimal("3200.01"), new BigDecimal("5250.00"), new BigDecimal("20.00"), new BigDecimal("302.50"), true),
            new TaxBracket(5, new BigDecimal("5250.01"), new BigDecimal("7800.00"), new BigDecimal("25.00"), new BigDecimal("565.00"), true),
            new TaxBracket(6, new BigDecimal("7800.01"), new BigDecimal("10900.00"), new BigDecimal("30.00"), new BigDecimal("955.00"), true),
            new TaxBracket(7, new BigDecimal("10900.01"), null, new BigDecimal("35.00"), new BigDecimal("1500.00"), true)
    );

    public static PayrollPolicy defaultPolicy() {
        return new PayrollPolicy(
                "Employee Information System", "ETB",
                new BigDecimal("22"), new BigDecimal("160"), new BigDecimal("1.50"),
                new BigDecimal("7.00"), new BigDecimal("11.00"), DEFAULT_BRACKETS);
    }

    public static PayrollCalculation calculateEntry(
            int employeeId, String employeeName, BigDecimal baseSalary,
            BigDecimal allowances, BigDecimal overtimeHours, int unpaidLeaveDays, BigDecimal otherDeductions) {
        return calculateEntry(employeeId, employeeName, baseSalary, allowances, BigDecimal.ZERO,
                overtimeHours, unpaidLeaveDays, otherDeductions, defaultPolicy());
    }

    public static PayrollCalculation calculateEntry(
            int employeeId,
            String employeeName,
            BigDecimal baseSalary,
            BigDecimal allowances,
            BigDecimal bonuses,
            BigDecimal overtimeHours,
            int unpaidLeaveDays,
            BigDecimal otherDeductions,
            PayrollPolicy policy) {
        BigDecimal safeBase = baseSalary.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal safeAllowances = allowances.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal safeBonuses = bonuses.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal safeOtHours = overtimeHours.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal safeOther = otherDeductions.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        BigDecimal monthlyHours = policy.monthlyHours().compareTo(BigDecimal.ZERO) > 0
                ? policy.monthlyHours() : new BigDecimal("160");
        BigDecimal workingDays = policy.workingDaysPerMonth().compareTo(BigDecimal.ZERO) > 0
                ? policy.workingDaysPerMonth() : new BigDecimal("22");

        BigDecimal hourlyRate = safeBase.divide(monthlyHours, 6, RoundingMode.HALF_UP);
        BigDecimal overtimePay = hourlyRate.multiply(policy.overtimeMultiplier())
                .multiply(safeOtHours).setScale(2, RoundingMode.HALF_UP);

        BigDecimal dailyRate = safeBase.divide(workingDays, 6, RoundingMode.HALF_UP);
        BigDecimal unpaidDeduction = dailyRate.multiply(BigDecimal.valueOf(Math.max(0, unpaidLeaveDays)))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal grossPay = safeBase.add(safeAllowances).add(safeBonuses).add(overtimePay)
                .subtract(unpaidDeduction).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        BigDecimal tax = computeTax(grossPay, policy.brackets());
        BigDecimal empPension = safeBase.multiply(policy.employeePensionRate())
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal employerPension = safeBase.multiply(policy.employerPensionRate())
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);

        BigDecimal netPay = grossPay.subtract(tax).subtract(empPension).subtract(safeOther)
                .max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        return new PayrollCalculation(
                employeeId, employeeName, safeBase, safeAllowances, safeBonuses,
                safeOtHours, overtimePay, Math.max(0, unpaidLeaveDays), unpaidDeduction,
                grossPay, tax, empPension, employerPension, safeOther, netPay);
    }

    public static BigDecimal computeTax(BigDecimal gross, List<TaxBracket> brackets) {
        List<TaxBracket> active = (brackets == null || brackets.isEmpty()) ? DEFAULT_BRACKETS : brackets;
        if (gross.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        TaxBracket matched = null;
        for (TaxBracket b : active) {
            if (!b.active()) {
                continue;
            }
            boolean aboveMin = gross.compareTo(b.minIncome()) >= 0;
            boolean belowMax = b.maxIncome() == null || gross.compareTo(b.maxIncome()) <= 0;
            if (aboveMin && belowMax) {
                matched = b;
                break;
            }
            if (aboveMin) {
                matched = b;
            }
        }
        if (matched == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal tax = gross.multiply(matched.ratePercent())
                .divide(HUNDRED, 6, RoundingMode.HALF_UP)
                .subtract(matched.deductionAmount())
                .max(BigDecimal.ZERO);
        return tax.setScale(2, RoundingMode.HALF_UP);
    }

    public TableData listRuns(Session session) throws SQLException {
        return JdbcHelper.read(session,
                "SELECT r.id AS RunID, r.pay_year AS Year, r.pay_month AS Month, r.status AS Status, "
                        + "COUNT(e.id) AS Employees, COALESCE(SUM(e.gross_pay), 0.00) AS TotalGross, "
                        + "COALESCE(SUM(e.tax_deduction), 0.00) AS TotalTax, "
                        + "COALESCE(SUM(e.employee_pension), 0.00) AS TotalEmpPension, "
                        + "COALESCE(SUM(e.net_pay), 0.00) AS TotalNetPay, "
                        + "r.generated_by AS GeneratedBy, r.generated_at AS GeneratedAt, "
                        + "r.finalized_by AS FinalizedBy, r.finalized_at AS FinalizedAt "
                        + "FROM employeeinfo.payroll_run r "
                        + "LEFT JOIN employeeinfo.payroll_entry e ON e.run_id = r.id "
                        + "GROUP BY r.id, r.pay_year, r.pay_month, r.status, r.generated_by, r.generated_at, r.finalized_by, r.finalized_at "
                        + "ORDER BY r.pay_year DESC, r.pay_month DESC");
    }

    public TableData listEntries(Session session, int year, int month) throws SQLException {
        String base = "SELECT pe.id AS EntryID, pe.run_id AS RunID, r.status AS RunStatus, "
                + "pe.employee_id AS EmployeeID, "
                + "COALESCE(e.employee_code, CONCAT('EMP-', LPAD(e.id, 4, '0'))) AS Code, "
                + "CONCAT(e.firstname, ' ', e.lastname) AS Employee, "
                + "pe.base_salary AS BaseSalary, pe.allowances AS Allowances, pe.bonuses AS Bonuses, "
                + "pe.overtime_hours AS OvertimeHrs, pe.overtime_pay AS OvertimePay, "
                + "pe.unpaid_leave_days AS UnpaidDays, pe.unpaid_leave_deduction AS UnpaidDeduction, "
                + "pe.gross_pay AS GrossPay, pe.tax_deduction AS Tax, "
                + "pe.employee_pension AS EmpPension, pe.employer_pension AS ErPension, "
                + "pe.other_deductions AS OtherDeductions, pe.net_pay AS NetPay, pe.notes AS Notes "
                + "FROM employeeinfo.payroll_entry pe "
                + "JOIN employeeinfo.payroll_run r ON r.id = pe.run_id "
                + "JOIN employeeinfo.employee e ON e.id = pe.employee_id ";
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            return JdbcHelper.read(session,
                    base + "WHERE r.pay_year = ? AND r.pay_month = ? ORDER BY pe.employee_id",
                    year, month);
        }
        return JdbcHelper.read(session,
                base + "WHERE pe.employee_id = ? AND r.status = 'FINALIZED' ORDER BY r.pay_year DESC, r.pay_month DESC",
                session.employeeId());
    }

    public int generateRun(Session session, int year, int month) {
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());
        SettingsAndCommsDao settingsDao = new SettingsAndCommsDao();

        return JdbcHelper.inTransaction(session, connection -> {
            PayrollPolicy policy = settingsDao.loadPayrollPolicy(connection);
            Integer existingRunId = null;
            String existingStatus = null;
            try (PreparedStatement check = connection.prepareStatement(
                    "SELECT id, status FROM employeeinfo.payroll_run WHERE pay_year = ? AND pay_month = ? FOR UPDATE")) {
                check.setInt(1, year);
                check.setInt(2, month);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        existingRunId = rs.getInt(1);
                        existingStatus = rs.getString(2);
                    }
                }
            }
            if ("FINALIZED".equals(existingStatus)) {
                throw new IllegalArgumentException(
                        "Payroll for " + year + "-" + String.format("%02d", month) + " is already finalized.");
            }
            int runId;
            if (existingRunId == null) {
                try (PreparedStatement insertRun = connection.prepareStatement(
                        "INSERT INTO employeeinfo.payroll_run (pay_year, pay_month, status, generated_by) "
                                + "VALUES (?, ?, 'DRAFT', ?)", Statement.RETURN_GENERATED_KEYS)) {
                    insertRun.setInt(1, year);
                    insertRun.setInt(2, month);
                    insertRun.setString(3, session.username());
                    insertRun.executeUpdate();
                    try (ResultSet keys = insertRun.getGeneratedKeys()) {
                        keys.next();
                        runId = keys.getInt(1);
                    }
                }
            } else {
                runId = existingRunId;
                try (PreparedStatement del = connection.prepareStatement(
                        "DELETE FROM employeeinfo.payroll_entry WHERE run_id = ?")) {
                    del.setInt(1, runId);
                    del.executeUpdate();
                }
            }

            List<PayrollCalculation> rows = new ArrayList<>();
            String empSql = "SELECT e.id, CONCAT(e.firstname, ' ', e.lastname), "
                    + "COALESCE((SELECT sh.new_salary FROM employeeinfo.salary_history sh "
                    + "WHERE sh.employee_id = e.id AND sh.effective_date <= ? "
                    + "ORDER BY sh.effective_date DESC, sh.id DESC LIMIT 1), e.salary) AS effective_salary, "
                    + "COALESCE((SELECT SUM(a.overtime_minutes) FROM employeeinfo.attendance a "
                    + "WHERE a.employee_id = e.id AND a.work_date BETWEEN ? AND ?), 0) AS ot_mins, "
                    + "COALESCE((SELECT SUM(lr.working_days) FROM employeeinfo.leave_request lr "
                    + "WHERE lr.employee_id = e.id AND lr.status = 'APPROVED' AND UPPER(lr.leave_type) = 'UNPAID' "
                    + "AND lr.start_date BETWEEN ? AND ?), 0) AS unpaid_days "
                    + "FROM employeeinfo.employee e "
                    + "WHERE e.deleted_at IS NULL ORDER BY e.id";
            try (PreparedStatement empStmt = connection.prepareStatement(empSql)) {
                empStmt.setDate(1, Date.valueOf(end));
                empStmt.setDate(2, Date.valueOf(start));
                empStmt.setDate(3, Date.valueOf(end));
                empStmt.setDate(4, Date.valueOf(start));
                empStmt.setDate(5, Date.valueOf(end));
                try (ResultSet rs = empStmt.executeQuery()) {
                    while (rs.next()) {
                        int empId = rs.getInt(1);
                        String empName = rs.getString(2);
                        BigDecimal salary = rs.getBigDecimal(3);
                        BigDecimal otHours = BigDecimal.valueOf(rs.getInt(4))
                                .divide(new BigDecimal("60"), 2, RoundingMode.HALF_UP);
                        int unpaidDays = rs.getInt(5);
                        rows.add(calculateEntry(empId, empName, salary, BigDecimal.ZERO, BigDecimal.ZERO,
                                otHours, unpaidDays, BigDecimal.ZERO, policy));
                    }
                }
            }

            try (PreparedStatement insertEntry = connection.prepareStatement(
                    "INSERT INTO employeeinfo.payroll_entry "
                            + "(run_id, employee_id, base_salary, allowances, bonuses, overtime_hours, overtime_pay, "
                            + "unpaid_leave_days, unpaid_leave_deduction, gross_pay, tax_deduction, "
                            + "employee_pension, employer_pension, other_deductions, net_pay, notes) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '')")) {
                for (PayrollCalculation calc : rows) {
                    insertEntry.setInt(1, runId);
                    insertEntry.setInt(2, calc.employeeId());
                    insertEntry.setBigDecimal(3, calc.baseSalary());
                    insertEntry.setBigDecimal(4, calc.allowances());
                    insertEntry.setBigDecimal(5, calc.bonuses());
                    insertEntry.setBigDecimal(6, calc.overtimeHours());
                    insertEntry.setBigDecimal(7, calc.overtimePay());
                    insertEntry.setInt(8, calc.unpaidLeaveDays());
                    insertEntry.setBigDecimal(9, calc.unpaidLeaveDeduction());
                    insertEntry.setBigDecimal(10, calc.grossPay());
                    insertEntry.setBigDecimal(11, calc.taxDeduction());
                    insertEntry.setBigDecimal(12, calc.employeePension());
                    insertEntry.setBigDecimal(13, calc.employerPension());
                    insertEntry.setBigDecimal(14, calc.otherDeductions());
                    insertEntry.setBigDecimal(15, calc.netPay());
                    insertEntry.addBatch();
                }
                insertEntry.executeBatch();
            }

            JdbcHelper.audit(connection, session.username(), "PAYROLL_GENERATED", "PAYROLL",
                    year + "-" + String.format("%02d", month), "SUCCESS", "employees=" + rows.size());
            return runId;
        });
    }

    public void updateDraftEntry(Session session, long entryId, BigDecimal allowances,
                                 BigDecimal bonuses, BigDecimal otherDeductions, String notes) {
        SettingsAndCommsDao settingsDao = new SettingsAndCommsDao();
        JdbcHelper.inTransaction(session, connection -> {
            PayrollPolicy policy = settingsDao.loadPayrollPolicy(connection);
            int employeeId;
            BigDecimal baseSalary;
            BigDecimal otHours;
            int unpaidDays;
            String runStatus;
            BigDecimal prevNet;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT pe.employee_id, pe.base_salary, pe.overtime_hours, pe.unpaid_leave_days, r.status, pe.net_pay "
                            + "FROM employeeinfo.payroll_entry pe "
                            + "JOIN employeeinfo.payroll_run r ON r.id = pe.run_id "
                            + "WHERE pe.id = ? FOR UPDATE")) {
                lookup.setLong(1, entryId);
                try (ResultSet rs = lookup.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Payroll entry not found.");
                    }
                    employeeId = rs.getInt(1);
                    baseSalary = rs.getBigDecimal(2);
                    otHours = rs.getBigDecimal(3);
                    unpaidDays = rs.getInt(4);
                    runStatus = rs.getString(5);
                    prevNet = rs.getBigDecimal(6);
                }
            }
            if (!"DRAFT".equals(runStatus)) {
                throw new IllegalArgumentException("Finalized payroll entries cannot be edited.");
            }
            PayrollCalculation calc = calculateEntry(
                    employeeId, "", baseSalary, allowances, bonuses, otHours, unpaidDays, otherDeductions, policy);
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE employeeinfo.payroll_entry SET allowances = ?, bonuses = ?, gross_pay = ?, "
                            + "tax_deduction = ?, employee_pension = ?, employer_pension = ?, "
                            + "other_deductions = ?, net_pay = ?, notes = ? WHERE id = ?")) {
                update.setBigDecimal(1, calc.allowances());
                update.setBigDecimal(2, calc.bonuses());
                update.setBigDecimal(3, calc.grossPay());
                update.setBigDecimal(4, calc.taxDeduction());
                update.setBigDecimal(5, calc.employeePension());
                update.setBigDecimal(6, calc.employerPension());
                update.setBigDecimal(7, calc.otherDeductions());
                update.setBigDecimal(8, calc.netPay());
                update.setString(9, notes == null ? "" : notes);
                update.setLong(10, entryId);
                update.executeUpdate();
            }
            JdbcHelper.audit(connection, session.username(), "PAYROLL_ENTRY_UPDATED", "PAYROLL",
                    "entry:" + entryId, "SUCCESS", "netPay " + prevNet + " -> " + calc.netPay());
            return null;
        });
    }

    public void finalizeRun(Session session, int year, int month) {
        JdbcHelper.inTransaction(session, connection -> {
            int runId;
            try (PreparedStatement lookup = connection.prepareStatement(
                    "SELECT id FROM employeeinfo.payroll_run WHERE pay_year = ? AND pay_month = ? AND status = 'DRAFT' FOR UPDATE")) {
                lookup.setInt(1, year);
                lookup.setInt(2, month);
                try (ResultSet rs = lookup.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("No draft payroll run found for " + year + "-" + month + ".");
                    }
                    runId = rs.getInt(1);
                }
            }
            try (PreparedStatement stmt = connection.prepareStatement(
                    "UPDATE employeeinfo.payroll_run SET status = 'FINALIZED', "
                            + "finalized_by = ?, finalized_at = CURRENT_TIMESTAMP WHERE id = ?")) {
                stmt.setString(1, session.username());
                stmt.setInt(2, runId);
                stmt.executeUpdate();
            }
            try (PreparedStatement empStmt = connection.prepareStatement(
                    "SELECT employee_id FROM employeeinfo.payroll_entry WHERE run_id = ?")) {
                empStmt.setInt(1, runId);
                try (ResultSet rs = empStmt.executeQuery()) {
                    String period = year + "-" + String.format("%02d", month);
                    while (rs.next()) {
                        JdbcHelper.notifyEmployee(connection, rs.getInt(1), "OK", "Payslip available",
                                "Your finalized payslip for " + period + " is now ready to view or print.",
                                "Payroll & Payslips");
                    }
                }
            }
            JdbcHelper.audit(connection, session.username(), "PAYROLL_FINALIZED", "PAYROLL",
                    year + "-" + String.format("%02d", month), "SUCCESS", "run:" + runId);
            return null;
        });
    }

    public PayslipDetail getPayslip(Session session, long entryId) throws SQLException {
        SettingsAndCommsDao settingsDao = new SettingsAndCommsDao();
        try (Connection connection = ConnectionPool.borrow()) {
            JdbcHelper.ensureActive(connection, session, false, false);
            PayrollPolicy policy = settingsDao.loadPayrollPolicy(connection);
            try (PreparedStatement stmt = connection.prepareStatement(
                    "SELECT r.id, r.pay_year, r.pay_month, r.status, e.id, "
                            + "COALESCE(e.employee_code, CONCAT('EMP-', LPAD(e.id, 4, '0'))), "
                            + "CONCAT(e.firstname, ' ', e.lastname), COALESCE(p.job_title, ''), "
                            + "COALESCE(d.name, p.department, ''), pe.base_salary, pe.allowances, pe.bonuses, "
                            + "pe.overtime_hours, pe.overtime_pay, pe.unpaid_leave_days, "
                            + "pe.unpaid_leave_deduction, pe.gross_pay, pe.tax_deduction, "
                            + "pe.employee_pension, pe.employer_pension, pe.other_deductions, "
                            + "pe.net_pay, pe.notes "
                            + "FROM employeeinfo.payroll_entry pe "
                            + "JOIN employeeinfo.payroll_run r ON r.id = pe.run_id "
                            + "JOIN employeeinfo.employee e ON e.id = pe.employee_id "
                            + "LEFT JOIN employeeinfo.hr_profile p ON p.employee_id = e.id "
                            + "LEFT JOIN employeeinfo.department d ON d.id = p.department_id "
                            + "WHERE pe.id = ?")) {
                stmt.setLong(1, entryId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Payslip not found.");
                    }
                    int empId = rs.getInt(5);
                    String status = rs.getString(4);
                    if (!session.hasRole(Role.ADMIN, Role.HR)) {
                        if (session.employeeId() == null || session.employeeId() != empId || !"FINALIZED".equals(status)) {
                            throw new IllegalArgumentException("You can only view your own finalized payslips.");
                        }
                    }
                    return new PayslipDetail(
                            rs.getInt(1), rs.getInt(2), rs.getInt(3), status,
                            policy.organizationName(), policy.currencySymbol(),
                            empId, rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9),
                            rs.getBigDecimal(10), rs.getBigDecimal(11), rs.getBigDecimal(12),
                            rs.getBigDecimal(13), rs.getBigDecimal(14), rs.getInt(15),
                            rs.getBigDecimal(16), rs.getBigDecimal(17), rs.getBigDecimal(18),
                            rs.getBigDecimal(19), rs.getBigDecimal(20), rs.getBigDecimal(21),
                            rs.getBigDecimal(22), rs.getString(23));
                }
            }
        }
    }
}
