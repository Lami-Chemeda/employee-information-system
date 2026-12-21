package com.eims.api;

import com.eims.api.dto.Dtos.PayslipView;
import com.eims.api.entity.TaxBracket;
import com.eims.api.service.GovernanceService.PayrollPolicy;
import com.eims.api.service.LeaveAndAttendanceService;
import com.eims.api.service.LeaveAndAttendanceService.ShiftEvaluation;
import com.eims.api.service.PayrollService;
import com.eims.api.service.PayrollService.PayrollCalc;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PayrollAndLeaveUnitTest {

    private static TaxBracket bracket(String min, String max, String rate, String deduction) {
        TaxBracket tb = new TaxBracket();
        tb.setMinIncome(new BigDecimal(min));
        tb.setMaxIncome(max == null ? null : new BigDecimal(max));
        tb.setRatePercent(new BigDecimal(rate));
        tb.setDeductionAmount(new BigDecimal(deduction));
        tb.setActive(true);
        return tb;
    }

    private static PayrollPolicy ethiopianPolicy() {
        return new PayrollPolicy(
                "Employee Information System",
                "ETB",
                new BigDecimal("22"),
                new BigDecimal("160"),
                new BigDecimal("1.5"),
                new BigDecimal("7"),
                new BigDecimal("11"),
                List.of(
                        bracket("0.00", "600.00", "0.00", "0.00"),
                        bracket("600.01", "1650.00", "10.00", "60.00"),
                        bracket("1650.01", "3200.00", "15.00", "142.50"),
                        bracket("3200.01", "5250.00", "20.00", "302.50"),
                        bracket("5250.01", "7800.00", "25.00", "565.00"),
                        bracket("7800.01", "10900.00", "30.00", "955.00"),
                        bracket("10900.01", null, "35.00", "1500.00")
                )
        );
    }

    @Test
    void countsWorkingDaysExcludingWeekendsAndPublicHolidays() {
        LocalDate start = LocalDate.of(2026, 3, 2); // Monday
        LocalDate end = LocalDate.of(2026, 3, 8);   // Sunday (5 weekdays, minus 1 holiday = 4)
        int days = LeaveAndAttendanceService.countWorkingDays(
                start, end, Set.of(LocalDate.of(2026, 3, 4))
        );
        assertEquals(4, days);
        assertEquals(0, LeaveAndAttendanceService.countWorkingDays(end, start, Set.of()));
    }

    @Test
    void evaluatesShiftLatenessBreaksAndOvertime() {
        ShiftEvaluation onTime = LeaveAndAttendanceService.evaluateShift(
                LocalDateTime.of(2026, 3, 5, 8, 5),
                LocalDateTime.of(2026, 3, 5, 17, 45),
                LocalTime.of(8, 0), 10, 60, 480
        );
        assertEquals("PRESENT", onTime.status());
        assertEquals(0, onTime.lateMinutes());
        assertEquals(520, onTime.workedMinutes());
        assertEquals(40, onTime.overtimeMinutes());

        ShiftEvaluation late = LeaveAndAttendanceService.evaluateShift(
                LocalDateTime.of(2026, 3, 5, 8, 25),
                null,
                LocalTime.of(8, 0), 10, 60, 480
        );
        assertEquals("LATE", late.status());
        assertEquals(25, late.lateMinutes());
    }

    @Test
    void computesEthiopianTaxBracketsPensionOvertimeAndUnpaidDeductions() {
        PayrollCalc calc = PayrollService.calculate(
                new BigDecimal("10000.00"),
                new BigDecimal("1000.00"),
                new BigDecimal("500.00"),
                new BigDecimal("8.00"),
                0,
                new BigDecimal("200.00"),
                ethiopianPolicy()
        );
        // Overtime = (10000 / 160) * 1.5 * 8 = 750.00; Gross = 12250.00
        assertEquals(new BigDecimal("750.00"), calc.overtimePay());
        assertEquals(new BigDecimal("12250.00"), calc.grossPay());
        // Tax = 12250 * 0.35 - 1500 = 2787.50
        assertEquals(new BigDecimal("2787.50"), calc.taxDeduction());
        // Employee pension = 7% of 10000 = 700.00; Employer pension = 11% = 1100.00
        assertEquals(new BigDecimal("700.00"), calc.employeePension());
        assertEquals(new BigDecimal("1100.00"), calc.employerPension());
        // Net = 12250 - 2787.50 - 700 - 200 = 8562.50
        assertEquals(new BigDecimal("8562.50"), calc.netPay());

        byte[] pdf = PayrollService.renderPayslipPdf(new PayslipView(
                1L, 1, 2026, 3, "FINALIZED", "EIS Corp", "ETB",
                2, "EMP-0002", "Kene Tesfaye", "Engineer", "Engineering",
                "CBE-1000123", "0012345",
                calc.baseSalary(), calc.allowances(), calc.bonuses(),
                calc.overtimeHours(), calc.overtimePay(), calc.unpaidLeaveDays(),
                calc.unpaidLeaveDeduction(), calc.grossPay(), calc.taxDeduction(),
                calc.employeePension(), calc.employerPension(), calc.otherDeductions(),
                calc.netPay(), ""));
        String pdfText = new String(pdf, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(pdfText.startsWith("%PDF-1.4"));
        assertTrue(pdfText.contains("Official Payslip"));
        assertTrue(pdfText.endsWith("%%EOF\n"));
    }
}
