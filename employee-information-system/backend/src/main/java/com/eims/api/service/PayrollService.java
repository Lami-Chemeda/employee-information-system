package com.eims.api.service;

import com.eims.api.dto.Dtos.PayrollEntryUpdateDto;
import com.eims.api.dto.Dtos.PayslipView;
import com.eims.api.entity.Department;
import com.eims.api.entity.Employee;
import com.eims.api.entity.HrProfile;
import com.eims.api.entity.PayrollEntry;
import com.eims.api.entity.PayrollRun;
import com.eims.api.entity.SalaryHistory;
import com.eims.api.entity.TaxBracket;
import com.eims.api.repository.AttendanceRepository;
import com.eims.api.repository.DepartmentRepository;
import com.eims.api.repository.EmployeeRepository;
import com.eims.api.repository.HrProfileRepository;
import com.eims.api.repository.LeaveRequestRepository;
import com.eims.api.repository.PayrollEntryRepository;
import com.eims.api.repository.PayrollRunRepository;
import com.eims.api.repository.SalaryHistoryRepository;
import com.eims.api.service.GovernanceService.PayrollPolicy;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PayrollService {
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record PayrollCalc(
            BigDecimal baseSalary, BigDecimal allowances, BigDecimal bonuses,
            BigDecimal overtimeHours, BigDecimal overtimePay,
            int unpaidLeaveDays, BigDecimal unpaidLeaveDeduction,
            BigDecimal grossPay, BigDecimal taxDeduction,
            BigDecimal employeePension, BigDecimal employerPension,
            BigDecimal otherDeductions, BigDecimal netPay
    ) {}

    private final PayrollRunRepository runRepo;
    private final PayrollEntryRepository entryRepo;
    private final EmployeeRepository empRepo;
    private final HrProfileRepository profileRepo;
    private final DepartmentRepository deptRepo;
    private final SalaryHistoryRepository salaryHistoryRepo;
    private final AttendanceRepository attRepo;
    private final LeaveRequestRepository leaveRepo;
    private final GovernanceService governance;

    public PayrollService(
            PayrollRunRepository runRepo, PayrollEntryRepository entryRepo,
            EmployeeRepository empRepo, HrProfileRepository profileRepo,
            DepartmentRepository deptRepo, SalaryHistoryRepository salaryHistoryRepo,
            AttendanceRepository attRepo, LeaveRequestRepository leaveRepo,
            GovernanceService governance) {
        this.runRepo = runRepo;
        this.entryRepo = entryRepo;
        this.empRepo = empRepo;
        this.profileRepo = profileRepo;
        this.deptRepo = deptRepo;
        this.salaryHistoryRepo = salaryHistoryRepo;
        this.attRepo = attRepo;
        this.leaveRepo = leaveRepo;
        this.governance = governance;
    }

    public static PayrollCalc calculate(
            BigDecimal baseSalary, BigDecimal allowances, BigDecimal bonuses,
            BigDecimal overtimeHours, int unpaidLeaveDays, BigDecimal otherDeductions,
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
        BigDecimal erPension = safeBase.multiply(policy.employerPensionRate())
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal netPay = grossPay.subtract(tax).subtract(empPension).subtract(safeOther)
                .max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        return new PayrollCalc(safeBase, safeAllowances, safeBonuses, safeOtHours, overtimePay,
                Math.max(0, unpaidLeaveDays), unpaidDeduction, grossPay, tax, empPension, erPension,
                safeOther, netPay);
    }

    public static BigDecimal computeTax(BigDecimal gross, List<TaxBracket> brackets) {
        if (gross.compareTo(BigDecimal.ZERO) <= 0 || brackets == null || brackets.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        TaxBracket matched = null;
        for (TaxBracket b : brackets) {
            if (!b.isActive()) continue;
            boolean above = gross.compareTo(b.getMinIncome()) >= 0;
            boolean below = b.getMaxIncome() == null || gross.compareTo(b.getMaxIncome()) <= 0;
            if (above && below) {
                matched = b;
                break;
            }
            if (above) {
                matched = b;
            }
        }
        if (matched == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return gross.multiply(matched.getRatePercent())
                .divide(HUNDRED, 6, RoundingMode.HALF_UP)
                .subtract(matched.getDeductionAmount())
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public List<Map<String, Object>> listRuns() {
        return runRepo.findAllByOrderByPayYearDescPayMonthDesc().stream().map(r -> {
            List<PayrollEntry> entries = entryRepo.findByRunIdOrderByEmployeeIdAsc(r.getId());
            BigDecimal totalGross = entries.stream().map(PayrollEntry::getGrossPay).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalNet = entries.stream().map(PayrollEntry::getNetPay).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalTax = entries.stream().map(PayrollEntry::getTaxDeduction).reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("payYear", r.getPayYear());
            m.put("payMonth", r.getPayMonth());
            m.put("status", r.getStatus());
            m.put("employees", entries.size());
            m.put("totalGross", totalGross);
            m.put("totalTax", totalTax);
            m.put("totalNetPay", totalNet);
            m.put("generatedBy", r.getGeneratedBy());
            m.put("generatedAt", r.getGeneratedAt());
            m.put("finalizedBy", r.getFinalizedBy());
            m.put("finalizedAt", r.getFinalizedAt());
            return m;
        }).toList();
    }

    public List<PayslipView> listEntries(String role, Integer actorEmpId, int year, int month) {
        PayrollPolicy policy = governance.loadPayrollPolicy();
        Map<Integer, Employee> emps = empRepo.findAll().stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<Integer, HrProfile> profiles = profileRepo.findAll().stream().collect(Collectors.toMap(HrProfile::getEmployeeId, p -> p));
        Map<Integer, Department> depts = deptRepo.findAll().stream().collect(Collectors.toMap(Department::getId, d -> d));

        if ("ADMIN".equals(role) || "HR".equals(role)) {
            PayrollRun run = runRepo.findByPayYearAndPayMonth(year, month).orElse(null);
            if (run == null) return List.of();
            return entryRepo.findByRunIdOrderByEmployeeIdAsc(run.getId()).stream()
                    .map(pe -> toPayslipView(pe, run, policy, emps, profiles, depts)).toList();
        }
        Map<Integer, PayrollRun> runs = runRepo.findAll().stream().collect(Collectors.toMap(PayrollRun::getId, r -> r));
        return entryRepo.findByEmployeeIdOrderByIdDesc(actorEmpId).stream()
                .filter(pe -> {
                    PayrollRun r = runs.get(pe.getRunId());
                    return r != null && "FINALIZED".equals(r.getStatus());
                })
                .map(pe -> toPayslipView(pe, runs.get(pe.getRunId()), policy, emps, profiles, depts))
                .toList();
    }

    @Transactional
    public PayrollRun generateRun(String actor, int year, int month) {
        PayrollPolicy policy = governance.loadPayrollPolicy();
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());

        PayrollRun run = runRepo.findByPayYearAndPayMonth(year, month).orElseGet(() -> {
            PayrollRun r = new PayrollRun();
            r.setPayYear(year);
            r.setPayMonth(month);
            r.setStatus("DRAFT");
            r.setGeneratedBy(actor);
            return runRepo.save(r);
        });
        if ("FINALIZED".equals(run.getStatus())) {
            throw new IllegalArgumentException("Payroll for " + year + "-" + String.format("%02d", month) + " is already finalized.");
        }
        entryRepo.deleteByRunId(run.getId());

        List<Employee> activeEmps = empRepo.findByDeletedAtIsNullOrderByIdAsc();
        for (Employee emp : activeEmps) {
            BigDecimal effectiveSalary = salaryHistoryRepo
                    .findTopByEmployeeIdAndEffectiveDateLessThanEqualOrderByEffectiveDateDescIdDesc(emp.getId(), end)
                    .map(SalaryHistory::getNewSalary)
                    .orElse(emp.getSalary());
            int otMins = attRepo.sumOvertimeMinutes(emp.getId(), start, end);
            BigDecimal otHours = BigDecimal.valueOf(otMins).divide(new BigDecimal("60"), 2, RoundingMode.HALF_UP);
            int unpaidDays = leaveRepo.sumUnpaidLeaveDays(emp.getId(), start, end);

            PayrollCalc calc = calculate(effectiveSalary, BigDecimal.ZERO, BigDecimal.ZERO,
                    otHours, unpaidDays, BigDecimal.ZERO, policy);

            PayrollEntry pe = new PayrollEntry();
            pe.setRunId(run.getId());
            pe.setEmployeeId(emp.getId());
            pe.setBaseSalary(calc.baseSalary());
            pe.setAllowances(calc.allowances());
            pe.setBonuses(calc.bonuses());
            pe.setOvertimeHours(calc.overtimeHours());
            pe.setOvertimePay(calc.overtimePay());
            pe.setUnpaidLeaveDays(calc.unpaidLeaveDays());
            pe.setUnpaidLeaveDeduction(calc.unpaidLeaveDeduction());
            pe.setGrossPay(calc.grossPay());
            pe.setTaxDeduction(calc.taxDeduction());
            pe.setEmployeePension(calc.employeePension());
            pe.setEmployerPension(calc.employerPension());
            pe.setOtherDeductions(calc.otherDeductions());
            pe.setNetPay(calc.netPay());
            entryRepo.save(pe);
        }
        governance.audit(actor, "PAYROLL_GENERATED", "PAYROLL",
                year + "-" + String.format("%02d", month), "SUCCESS", "employees=" + activeEmps.size());
        return run;
    }

    @Transactional
    public PayrollEntry updateDraftEntry(String actor, Long entryId, PayrollEntryUpdateDto dto) {
        PayrollEntry pe = entryRepo.findById(entryId)
                .orElseThrow(() -> new IllegalArgumentException("Payroll entry not found."));
        PayrollRun run = runRepo.findById(pe.getRunId())
                .orElseThrow(() -> new IllegalArgumentException("Payroll run not found."));
        if (!"DRAFT".equals(run.getStatus())) {
            throw new IllegalArgumentException("Finalized payroll entries cannot be edited.");
        }
        PayrollPolicy policy = governance.loadPayrollPolicy();
        BigDecimal prevNet = pe.getNetPay();
        PayrollCalc calc = calculate(pe.getBaseSalary(), dto.allowances(), dto.bonuses(),
                pe.getOvertimeHours(), pe.getUnpaidLeaveDays(), dto.otherDeductions(), policy);
        pe.setAllowances(calc.allowances());
        pe.setBonuses(calc.bonuses());
        pe.setGrossPay(calc.grossPay());
        pe.setTaxDeduction(calc.taxDeduction());
        pe.setEmployeePension(calc.employeePension());
        pe.setEmployerPension(calc.employerPension());
        pe.setOtherDeductions(calc.otherDeductions());
        pe.setNetPay(calc.netPay());
        pe.setNotes(dto.notes() == null ? "" : dto.notes().trim());
        PayrollEntry saved = entryRepo.save(pe);
        governance.audit(actor, "PAYROLL_ENTRY_UPDATED", "PAYROLL", "entry:" + entryId,
                "SUCCESS", "netPay " + prevNet + " -> " + calc.netPay());
        return saved;
    }

    @Transactional
    public PayrollRun finalizeRun(String actor, int year, int month) {
        PayrollRun run = runRepo.findByPayYearAndPayMonth(year, month)
                .orElseThrow(() -> new IllegalArgumentException("No payroll run found for " + year + "-" + month));
        if (!"DRAFT".equals(run.getStatus())) {
            throw new IllegalArgumentException("Payroll run is already finalized.");
        }
        run.setStatus("FINALIZED");
        run.setFinalizedBy(actor);
        run.setFinalizedAt(Instant.now());
        PayrollRun saved = runRepo.save(run);

        String period = year + "-" + String.format("%02d", month);
        for (PayrollEntry pe : entryRepo.findByRunIdOrderByEmployeeIdAsc(run.getId())) {
            governance.notifyEmployee(pe.getEmployeeId(), "OK", "Payslip available",
                    "Your finalized payslip for " + period + " is now ready.", "payroll");
        }
        governance.audit(actor, "PAYROLL_FINALIZED", "PAYROLL", period, "SUCCESS", "run:" + run.getId());
        return saved;
    }

    public PayslipView getPayslip(String role, Integer actorEmpId, Long entryId) {
        PayrollEntry pe = entryRepo.findById(entryId)
                .orElseThrow(() -> new IllegalArgumentException("Payslip not found."));
        PayrollRun run = runRepo.findById(pe.getRunId())
                .orElseThrow(() -> new IllegalArgumentException("Payroll run not found."));
        if (!"ADMIN".equals(role) && !"HR".equals(role)) {
            if (actorEmpId == null || !actorEmpId.equals(pe.getEmployeeId()) || !"FINALIZED".equals(run.getStatus())) {
                throw new IllegalArgumentException("You can only view your own finalized payslips.");
            }
        }
        PayrollPolicy policy = governance.loadPayrollPolicy();
        Map<Integer, Employee> emps = empRepo.findAll().stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<Integer, HrProfile> profiles = profileRepo.findAll().stream().collect(Collectors.toMap(HrProfile::getEmployeeId, p -> p));
        Map<Integer, Department> depts = deptRepo.findAll().stream().collect(Collectors.toMap(Department::getId, d -> d));
        return toPayslipView(pe, run, policy, emps, profiles, depts);
    }

    private static PayslipView toPayslipView(PayrollEntry pe, PayrollRun run, PayrollPolicy policy,
                                             Map<Integer, Employee> emps, Map<Integer, HrProfile> profiles,
                                             Map<Integer, Department> depts) {
        Employee emp = emps.get(pe.getEmployeeId());
        HrProfile prof = profiles.get(pe.getEmployeeId());
        String deptName = "";
        if (prof != null) {
            if (prof.getDepartmentId() != null && depts.containsKey(prof.getDepartmentId())) {
                deptName = depts.get(prof.getDepartmentId()).getName();
            } else {
                deptName = prof.getDepartment();
            }
        }
        return new PayslipView(
                pe.getId(), run.getId(), run.getPayYear(), run.getPayMonth(), run.getStatus(),
                policy.organizationName(), policy.currencySymbol(), pe.getEmployeeId(),
                emp == null ? "#" + pe.getEmployeeId() : emp.getEmployeeCode(),
                emp == null ? "" : emp.fullName(),
                prof == null ? "" : prof.getJobTitle(),
                deptName,
                pe.getBaseSalary(), pe.getAllowances(), pe.getBonuses(),
                pe.getOvertimeHours(), pe.getOvertimePay(), pe.getUnpaidLeaveDays(),
                pe.getUnpaidLeaveDeduction(), pe.getGrossPay(), pe.getTaxDeduction(),
                pe.getEmployeePension(), pe.getEmployerPension(), pe.getOtherDeductions(),
                pe.getNetPay(), pe.getNotes());
    }
}
