package com.eims;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eims.dao.AttendanceDao;
import com.eims.dao.LeaveDao;
import com.eims.dao.PayrollDao;
import com.eims.model.CoreModels.EmployeeInput;
import com.eims.model.CoreModels.ProfileInput;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.DocumentInput;
import com.eims.model.HrModels.PayrollCalculation;
import com.eims.model.HrModels.PayrollPolicy;
import com.eims.model.HrModels.PayslipDetail;
import com.eims.model.HrModels.ReviewInput;
import com.eims.model.HrModels.TaxBracket;
import com.eims.service.ReportExportService;
import com.eims.service.ValidationUtils;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BusinessLogicUnitTest {
    @Test
    void countsWorkingDaysExcludingWeekendsAndHolidays() {
        LocalDate monday = LocalDate.of(2026, 12, 21);
        LocalDate sunday = LocalDate.of(2026, 12, 27);
        Set<LocalDate> holidays = Set.of(LocalDate.of(2026, 12, 25));
        assertEquals(4, LeaveDao.countWorkingDays(monday, sunday, holidays));
        assertEquals(0, LeaveDao.countWorkingDays(sunday, monday, holidays));
    }

    @Test
    void evaluatesShiftLatenessBreakOvertimeAndHalfDay() {
        LocalTime shiftStart = LocalTime.of(9, 0);
        var onTimeWithBreak = AttendanceDao.evaluate(
                LocalDateTime.of(2026, 12, 21, 9, 10),
                LocalDateTime.of(2026, 12, 21, 19, 10),
                shiftStart, 15, 60, 480);
        assertEquals(0, onTimeWithBreak.lateMinutes());
        assertEquals(540, onTimeWithBreak.workedMinutes());
        assertEquals(60, onTimeWithBreak.overtimeMinutes());
        assertEquals("PRESENT", onTimeWithBreak.status());

        var lateHalfDay = AttendanceDao.evaluate(
                LocalDateTime.of(2026, 12, 21, 9, 30),
                LocalDateTime.of(2026, 12, 21, 12, 0),
                shiftStart, 15, 60, 480);
        assertEquals(30, lateHalfDay.lateMinutes());
        assertEquals(150, lateHalfDay.workedMinutes());
        assertEquals("HALF_DAY", lateHalfDay.status());
    }

    @Test
    void calculatesPayrollWithConfigurableEthiopianTaxAndPensionRules() {
        PayrollCalculation calc = PayrollDao.calculateEntry(
                1, "Ada Lovelace",
                new BigDecimal("3200.00"),
                new BigDecimal("200.00"),
                new BigDecimal("100.00"),
                new BigDecimal("4.00"),
                2,
                new BigDecimal("50.00"),
                PayrollDao.defaultPolicy());

        // Hourly = 3200/160 = 20; 4h * 1.5 * 20 = 120.00
        assertEquals(new BigDecimal("120.00"), calc.overtimePay());
        // Daily = 3200/22 = 145.4545... * 2 = 290.91
        assertEquals(new BigDecimal("290.91"), calc.unpaidLeaveDeduction());
        // Gross = 3200 + 200 + 100 + 120 - 290.91 = 3329.09
        assertEquals(new BigDecimal("3329.09"), calc.grossPay());
        // Tax (3200.01-5250.00 @ 20% - 302.50): 3329.09 * 0.20 - 302.50 = 363.32
        assertEquals(new BigDecimal("363.32"), calc.taxDeduction());
        // Employee pension 7% of 3200 = 224.00; Employer 11% = 352.00
        assertEquals(new BigDecimal("224.00"), calc.employeePension());
        assertEquals(new BigDecimal("352.00"), calc.employerPension());
        // Net = 3329.09 - 363.32 - 224.00 - 50.00 = 2691.77
        assertEquals(new BigDecimal("2691.77"), calc.netPay());

        // Custom policy test (e.g. flat 10% bracket, 0% pension)
        PayrollPolicy custom = new PayrollPolicy(
                "Custom Org", "ETB", new BigDecimal("20"), new BigDecimal("160"),
                new BigDecimal("2.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                List.of(new TaxBracket(1, BigDecimal.ZERO, null, new BigDecimal("10.00"), BigDecimal.ZERO, true)));
        PayrollCalculation customCalc = PayrollDao.calculateEntry(
                2, "Bob", new BigDecimal("1000.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, 0, BigDecimal.ZERO, custom);
        assertEquals(new BigDecimal("100.00"), customCalc.taxDeduction());
        assertEquals(new BigDecimal("900.00"), customCalc.netPay());
    }

    @Test
    void validatesDomainInputsAndSanitizesCsvAndHtmlExports(@TempDir Path tempDir) throws Exception {
        Session staff = new Session("staff", Role.STAFF, 1, false);
        assertThrows(IllegalArgumentException.class, () -> ValidationUtils.requireRole(staff, Role.ADMIN, Role.HR));

        EmployeeInput validEmp = new EmployeeInput(
                null, "EMP-0001", "Lami", "Chemeda", "Addis Ababa", "Bole", "+251911000000",
                new BigDecimal("2500.00"), LocalDate.of(1998, 5, 10), 28, "M", "FULL_TIME",
                "Contact", "0911223344", "");
        ValidationUtils.validateEmployee(validEmp);
        assertTrue(ValidationUtils.resolveAge(LocalDate.of(2000, 1, 1), 16) >= 25);

        assertThrows(IllegalArgumentException.class, () -> ValidationUtils.validateProfile(
                new ProfileInput(1, "Dev", 1, "Eng", LocalDate.of(2026, 5, 1),
                        LocalDate.of(2026, 4, 1), "ACTIVE", "bad-email", 2)));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtils.validateReview(
                new ReviewInput(1, 2, "2026-Q4", 6, 4, 4, 4, 4, "", "", "", LocalDate.now())));
        ReviewInput structured = new ReviewInput(1, 2, "2026-Q4", 5, 4, 5, 4, 4, "Goals", "Strong", "None", LocalDate.now());
        ValidationUtils.validateReview(structured);
        assertEquals(4, structured.averageRating());

        assertThrows(IllegalArgumentException.class, () -> ValidationUtils.validateDocument(
                new DocumentInput(1, "EDUCATIONAL_CERT", "Degree", "", LocalDate.of(2026, 5, 1),
                        LocalDate.of(2026, 1, 1), "")));

        Path csv = tempDir.resolve("export.csv");
        TableData table = new TableData(
                new String[]{"Name", "Formula"},
                List.<Object[]>of(new Object[]{"Alice", "=CMD|' /C calc'!A0"}));
        ReportExportService.exportTableDataToCsv(table, csv);
        String content = Files.readString(csv);
        assertTrue(content.contains("\"'=CMD|' /C calc'!A0\""));

        String html = ReportExportService.renderPayslipHtml(new PayslipDetail(
                1, 2026, 12, "FINALIZED", "Test Org", "ETB", 1, "EMP-0001", "<script>alert(1)</script>",
                "Engineer", "Engineering", new BigDecimal("3000.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, 0, BigDecimal.ZERO, new BigDecimal("3000.00"),
                new BigDecimal("307.50"), new BigDecimal("210.00"), new BigDecimal("330.00"),
                BigDecimal.ZERO, new BigDecimal("2482.50"), "Bonus"));
        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(html.contains("ETB"));

        javax.swing.JTable swingTable = new javax.swing.JTable(
                new Object[][]{{"EMP-0001", "Alice <HR>"}},
                new String[]{"Code", "Name"});
        String reportHtml = ReportExportService.renderTableReportHtml("Employees", swingTable);
        assertTrue(reportHtml.contains("Alice &lt;HR&gt;"));
        assertTrue(reportHtml.contains("Rows: 1"));
    }

    @Test
    void validatesSelfRegistrationInputs() {
        ValidationUtils.validateRegistration("alice.dev", "Alice Lovelace", "alice@company.com",
                "+251911223344", "StrongPass1!".toCharArray(), "StrongPass1!".toCharArray());
        assertThrows(IllegalArgumentException.class, () -> ValidationUtils.validateRegistration(
                "ab", "Alice", "alice@company.com", "0911223344",
                "StrongPass1!".toCharArray(), "StrongPass1!".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtils.validateRegistration(
                "alice.dev", "Alice", "invalid-email", "0911223344",
                "StrongPass1!".toCharArray(), "StrongPass1!".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtils.validateRegistration(
                "alice.dev", "Alice", "alice@company.com", "0911223344",
                "StrongPass1!".toCharArray(), "Mismatch1!".toCharArray()));
    }

    @Test
    void parsesFlexibleDatesAndDateTimes() {
        assertEquals(LocalDate.of(1994, 2, 1), ValidationUtils.parseFlexibleDate("01/02/1994", "DOB"));
        assertEquals(LocalDate.of(1994, 2, 1), ValidationUtils.parseFlexibleDate("1994-02-01", "DOB"));
        assertEquals(LocalDate.of(1994, 2, 1), ValidationUtils.parseFlexibleDate("01-02-1994", "DOB"));
        assertEquals(LocalDate.of(1994, 2, 1), ValidationUtils.parseFlexibleDate("1994/02/01", "DOB"));
        assertNull(ValidationUtils.parseFlexibleDate("  ", "DOB"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtils.parseFlexibleDate("not-a-date", "DOB"));

        assertEquals(LocalDateTime.of(2026, 12, 21, 9, 15),
                ValidationUtils.parseFlexibleDateTime("2026-12-21 09:15", "Check-in"));
        assertEquals(LocalDateTime.of(2026, 12, 21, 9, 15),
                ValidationUtils.parseFlexibleDateTime("21/12/2026 09:15", "Check-in"));
    }
}
