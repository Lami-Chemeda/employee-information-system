package com.eims.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Domain models for leave policies, balances, shifts, configurable tax/pension rules, payroll, reviews, and documents.
 */
public final class HrModels {
    private HrModels() {
    }

    public record LeavePolicy(String code, String displayName, int annualQuota, boolean paid,
                              boolean active, int carryForwardMax, boolean requiresDocument) {
        @Override
        public String toString() {
            return displayName + " (" + code + ")";
        }
    }

    public record LeaveBalance(String code, String displayName, int quota, int usedDays, int pendingDays,
                               int adjustmentDays) {
        public int remainingDays() {
            return Math.max(0, quota + adjustmentDays - usedDays - pendingDays);
        }
    }

    public record WorkShift(int id, String name, String startTime, String endTime,
                            int graceMinutes, int breakMinutes, int standardMinutes, boolean overnight) {
        @Override
        public String toString() {
            return name + " (" + startTime + " - " + endTime + ")";
        }
    }

    public record TaxBracket(int id, BigDecimal minIncome, BigDecimal maxIncome,
                             BigDecimal ratePercent, BigDecimal deductionAmount, boolean active) {
    }

    public record PayrollPolicy(
            String organizationName,
            String currencySymbol,
            BigDecimal workingDaysPerMonth,
            BigDecimal monthlyHours,
            BigDecimal overtimeMultiplier,
            BigDecimal employeePensionRate,
            BigDecimal employerPensionRate,
            List<TaxBracket> brackets
    ) {
    }

    public record PayrollCalculation(
            int employeeId,
            String employeeName,
            BigDecimal baseSalary,
            BigDecimal allowances,
            BigDecimal bonuses,
            BigDecimal overtimeHours,
            BigDecimal overtimePay,
            int unpaidLeaveDays,
            BigDecimal unpaidLeaveDeduction,
            BigDecimal grossPay,
            BigDecimal taxDeduction,
            BigDecimal employeePension,
            BigDecimal employerPension,
            BigDecimal otherDeductions,
            BigDecimal netPay
    ) {
    }

    public record PayslipDetail(
            int runId,
            int year,
            int month,
            String runStatus,
            String organizationName,
            String currencySymbol,
            int employeeId,
            String employeeCode,
            String employeeName,
            String jobTitle,
            String department,
            BigDecimal baseSalary,
            BigDecimal allowances,
            BigDecimal bonuses,
            BigDecimal overtimeHours,
            BigDecimal overtimePay,
            int unpaidLeaveDays,
            BigDecimal unpaidLeaveDeduction,
            BigDecimal grossPay,
            BigDecimal taxDeduction,
            BigDecimal employeePension,
            BigDecimal employerPension,
            BigDecimal otherDeductions,
            BigDecimal netPay,
            String notes
    ) {
    }

    public record ReviewInput(
            int employeeId,
            Integer reviewerEmployeeId,
            String reviewPeriod,
            int qualityScore,
            int productivityScore,
            int teamworkScore,
            int communicationScore,
            int punctualityScore,
            String goalsSummary,
            String strengths,
            String improvements,
            LocalDate reviewedAt
    ) {
        public ReviewInput(int employeeId, Integer reviewerEmployeeId, String reviewPeriod, int rating,
                           String goalsSummary, String strengths, String improvements, LocalDate reviewedAt) {
            this(employeeId, reviewerEmployeeId, reviewPeriod, rating, rating, rating, rating, rating,
                    goalsSummary, strengths, improvements, reviewedAt);
        }

        public int averageRating() {
            return (int) Math.round(
                    (qualityScore + productivityScore + teamworkScore + communicationScore + punctualityScore) / 5.0);
        }
    }

    public record DocumentInput(
            int employeeId,
            String docType,
            String title,
            String filePath,
            LocalDate issueDate,
            LocalDate expiryDate,
            String notes
    ) {
    }
}
