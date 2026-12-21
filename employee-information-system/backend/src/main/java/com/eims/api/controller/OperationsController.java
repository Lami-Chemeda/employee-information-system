package com.eims.api.controller;

import com.eims.api.dto.Dtos.*;
import com.eims.api.entity.*;
import com.eims.api.security.UserPrincipal;
import com.eims.api.service.LeaveAndAttendanceService;
import com.eims.api.service.PayrollService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "Leave, Attendance & Payroll", description = "Leave policies, 2-stage approvals, shift attendance tracking, Ethiopian tax & pension payroll runs")
public class OperationsController {

    private final LeaveAndAttendanceService opsService;
    private final PayrollService payrollService;

    public OperationsController(LeaveAndAttendanceService opsService, PayrollService payrollService) {
        this.opsService = opsService;
        this.payrollService = payrollService;
    }

    // ---- Leave Policies & Holidays ----
    @GetMapping("/leave/policies")
    public List<LeavePolicy> policies(@RequestParam(defaultValue = "true") boolean onlyActive) {
        return opsService.listPolicies(onlyActive);
    }

    @PostMapping("/leave/policies")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public LeavePolicy savePolicy(@AuthenticationPrincipal UserPrincipal principal,
                                  @Valid @RequestBody LeavePolicyDto dto) {
        return opsService.savePolicy(principal.username(), dto);
    }

    @GetMapping("/leave/holidays")
    public List<Holiday> holidays() {
        return opsService.listHolidays();
    }

    @PostMapping("/leave/holidays")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Holiday saveHoliday(@AuthenticationPrincipal UserPrincipal principal,
                               @Valid @RequestBody HolidayDto dto) {
        return opsService.saveHoliday(principal.username(), dto);
    }

    @DeleteMapping("/leave/holidays/{date}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, String> deleteHoliday(@AuthenticationPrincipal UserPrincipal principal,
                                             @PathVariable LocalDate date) {
        opsService.deleteHoliday(principal.username(), date);
        return Map.of("message", "Holiday removed.");
    }

    // ---- Leave Balances & Requests ----
    @GetMapping("/leave/balances")
    public List<LeaveBalanceView> balances(@AuthenticationPrincipal UserPrincipal principal,
                                           @RequestParam(required = false) Integer employeeId,
                                           @RequestParam(defaultValue = "#{T(java.time.LocalDate).now().getYear()}") int year) {
        Integer target = ("ADMIN".equals(principal.role()) || "HR".equals(principal.role())) && employeeId != null
                ? employeeId : principal.employeeId();
        if (target == null) {
            return List.of();
        }
        return opsService.getBalances(target, year);
    }

    @GetMapping("/leave/balances/ledger")
    public List<Map<String, Object>> balanceLedger(@AuthenticationPrincipal UserPrincipal principal,
                                                   @RequestParam(required = false) Integer employeeId) {
        return opsService.listBalanceTransactions(principal.role(), principal.employeeId(), employeeId);
    }

    @PostMapping("/leave/balances/adjust")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, String> adjustBalance(@AuthenticationPrincipal UserPrincipal principal,
                                             @Valid @RequestBody AdjustBalanceDto dto) {
        opsService.adjustBalance(principal.username(), dto);
        return Map.of("message", "Leave balance adjusted.");
    }

    @GetMapping("/leave/requests")
    public List<Map<String, Object>> leaveRequests(@AuthenticationPrincipal UserPrincipal principal,
                                                   @RequestParam(required = false) String status) {
        return opsService.listRequests(principal.role(), principal.employeeId(), status);
    }

    @PostMapping("/leave/requests")
    public LeaveRequest requestLeave(@AuthenticationPrincipal UserPrincipal principal,
                                     @Valid @RequestBody LeaveRequestDto dto) {
        return opsService.requestLeave(principal.username(), principal.employeeId(), dto);
    }

    @PostMapping("/leave/requests/{id}/decide")
    @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')")
    public Map<String, String> decideLeave(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable Integer id,
                                           @Valid @RequestBody LeaveDecisionDto dto) {
        opsService.decideLeave(principal.username(), principal.role(), principal.employeeId(), id, dto);
        return Map.of("message", dto.approve() ? "Leave approved." : "Leave rejected.");
    }

    @PostMapping("/leave/requests/{id}/cancel")
    public Map<String, String> cancelLeave(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable Integer id) {
        opsService.cancelLeave(principal.username(), principal.employeeId(), id);
        return Map.of("message", "Leave request cancelled.");
    }

    // ---- Attendance & Shifts ----
    @GetMapping("/attendance")
    public List<Map<String, Object>> listAttendance(@AuthenticationPrincipal UserPrincipal principal,
                                                    @RequestParam(required = false) LocalDate from,
                                                    @RequestParam(required = false) LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(30);
        return opsService.listAttendance(principal.role(), principal.employeeId(), start, end);
    }

    @GetMapping("/attendance/monthly-summary")
    @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')")
    public List<Map<String, Object>> monthlySummary(@RequestParam int year, @RequestParam int month) {
        return opsService.monthlyAttendanceSummary(year, month);
    }

    @GetMapping("/attendance/shifts")
    public List<WorkShift> shifts() {
        return opsService.listShifts();
    }

    @PutMapping("/attendance/shifts/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public WorkShift updateShift(@AuthenticationPrincipal UserPrincipal principal,
                                 @PathVariable Integer id,
                                 @Valid @RequestBody ShiftDto dto) {
        return opsService.updateShift(principal.username(), id, dto);
    }

    @PostMapping("/attendance/check-in")
    public AttendanceRecord checkIn(@AuthenticationPrincipal UserPrincipal principal) {
        return opsService.checkIn(principal.username(), principal.employeeId());
    }

    @PostMapping("/attendance/check-out")
    public AttendanceRecord checkOut(@AuthenticationPrincipal UserPrincipal principal) {
        return opsService.checkOut(principal.username(), principal.employeeId());
    }

    @PostMapping("/attendance/flag-missed")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, Integer> flagMissed(@AuthenticationPrincipal UserPrincipal principal) {
        return Map.of("flagged", opsService.flagMissedCheckouts(principal.username()));
    }

    @PutMapping("/attendance/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public AttendanceRecord correctAttendance(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable Integer id,
                                              @Valid @RequestBody AttendanceCorrectionDto dto) {
        return opsService.correctAttendance(principal.username(), id, dto);
    }

    // ---- Payroll & Payslips ----
    @GetMapping("/payroll/runs")
    public List<Map<String, Object>> runs() {
        return payrollService.listRuns();
    }

    @GetMapping("/payroll/entries")
    public List<PayslipView> entries(@AuthenticationPrincipal UserPrincipal principal,
                                     @RequestParam int year,
                                     @RequestParam int month) {
        return payrollService.listEntries(principal.role(), principal.employeeId(), year, month);
    }

    @PostMapping("/payroll/runs/generate")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public PayrollRun generateRun(@AuthenticationPrincipal UserPrincipal principal,
                                  @Valid @RequestBody PayrollGenerateDto dto) {
        return payrollService.generateRun(principal.username(), dto.year(), dto.month());
    }

    @PutMapping("/payroll/entries/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public PayrollEntry updateDraftEntry(@AuthenticationPrincipal UserPrincipal principal,
                                         @PathVariable Long id,
                                         @Valid @RequestBody PayrollEntryUpdateDto dto) {
        return payrollService.updateDraftEntry(principal.username(), id, dto);
    }

    @PostMapping("/payroll/runs/finalize")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public PayrollRun finalizeRun(@AuthenticationPrincipal UserPrincipal principal,
                                  @Valid @RequestBody PayrollGenerateDto dto) {
        return payrollService.finalizeRun(principal.username(), dto.year(), dto.month());
    }

    @GetMapping("/payroll/payslips/{entryId}")
    public PayslipView payslip(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long entryId) {
        return payrollService.getPayslip(principal.role(), principal.employeeId(), entryId);
    }

    @GetMapping("/payroll/payslips/{entryId}/pdf")
    public ResponseEntity<byte[]> payslipPdf(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long entryId) {
        byte[] pdf = payrollService.generatePayslipPdf(principal.role(), principal.employeeId(), entryId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"payslip-" + entryId + ".pdf\"")
                .body(pdf);
    }
}
