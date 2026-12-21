package com.eims.api.service;

import com.eims.api.dto.Dtos.AdjustBalanceDto;
import com.eims.api.dto.Dtos.AttendanceCorrectionDto;
import com.eims.api.dto.Dtos.HolidayDto;
import com.eims.api.dto.Dtos.LeaveBalanceView;
import com.eims.api.dto.Dtos.LeaveDecisionDto;
import com.eims.api.dto.Dtos.LeavePolicyDto;
import com.eims.api.dto.Dtos.LeaveRequestDto;
import com.eims.api.dto.Dtos.ShiftDto;
import com.eims.api.entity.AttendanceRecord;
import com.eims.api.entity.Employee;
import com.eims.api.entity.Holiday;
import com.eims.api.entity.HrProfile;
import com.eims.api.entity.HrUser;
import com.eims.api.entity.LeaveBalanceTx;
import com.eims.api.entity.LeavePolicy;
import com.eims.api.entity.LeaveRequest;
import com.eims.api.entity.WorkShift;
import com.eims.api.repository.AttendanceRepository;
import com.eims.api.repository.EmployeeRepository;
import com.eims.api.repository.HolidayRepository;
import com.eims.api.repository.HrProfileRepository;
import com.eims.api.repository.HrUserRepository;
import com.eims.api.repository.LeaveBalanceTxRepository;
import com.eims.api.repository.LeavePolicyRepository;
import com.eims.api.repository.LeaveRequestRepository;
import com.eims.api.repository.WorkShiftRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeaveAndAttendanceService {
    public record ShiftEvaluation(int workedMinutes, int lateMinutes, int overtimeMinutes, String status) {}

    private final LeavePolicyRepository policyRepo;
    private final HolidayRepository holidayRepo;
    private final LeaveRequestRepository leaveRepo;
    private final LeaveBalanceTxRepository txRepo;
    private final WorkShiftRepository shiftRepo;
    private final AttendanceRepository attRepo;
    private final HrProfileRepository profileRepo;
    private final HrUserRepository userRepo;
    private final EmployeeRepository empRepo;
    private final GovernanceService governance;

    public LeaveAndAttendanceService(
            LeavePolicyRepository policyRepo, HolidayRepository holidayRepo,
            LeaveRequestRepository leaveRepo, LeaveBalanceTxRepository txRepo,
            WorkShiftRepository shiftRepo, AttendanceRepository attRepo,
            HrProfileRepository profileRepo, HrUserRepository userRepo,
            EmployeeRepository empRepo, GovernanceService governance) {
        this.policyRepo = policyRepo;
        this.holidayRepo = holidayRepo;
        this.leaveRepo = leaveRepo;
        this.txRepo = txRepo;
        this.shiftRepo = shiftRepo;
        this.attRepo = attRepo;
        this.profileRepo = profileRepo;
        this.userRepo = userRepo;
        this.empRepo = empRepo;
        this.governance = governance;
    }

    public static int countWorkingDays(LocalDate start, LocalDate end, Set<LocalDate> holidays) {
        if (start == null || end == null || start.isAfter(end)) return 0;
        int days = 0;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            DayOfWeek dow = d.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidays.contains(d)) {
                days++;
            }
        }
        return days;
    }

    public static ShiftEvaluation evaluateShift(LocalDateTime checkIn, LocalDateTime checkOut,
                                                LocalTime shiftStart, int graceMinutes,
                                                int breakMinutes, int standardMinutes) {
        LocalTime actualStart = checkIn.toLocalTime();
        LocalTime graceDeadline = shiftStart.plusMinutes(Math.max(0, graceMinutes));
        int lateMinutes = actualStart.isAfter(graceDeadline)
                ? (int) Duration.between(shiftStart, actualStart).toMinutes() : 0;
        String status = lateMinutes > 0 ? "LATE" : "PRESENT";
        int workedMinutes = 0;
        int overtimeMinutes = 0;
        if (checkOut != null) {
            int rawMinutes = (int) Math.max(0, Duration.between(checkIn, checkOut).toMinutes());
            int appliedBreak = rawMinutes > (standardMinutes / 2 + Math.max(0, breakMinutes))
                    ? Math.max(0, breakMinutes) : 0;
            workedMinutes = Math.max(0, rawMinutes - appliedBreak);
            overtimeMinutes = Math.max(0, workedMinutes - standardMinutes);
            if (workedMinutes < standardMinutes / 2) {
                status = "HALF_DAY";
            }
        }
        return new ShiftEvaluation(workedMinutes, lateMinutes, overtimeMinutes, status);
    }

    public List<LeavePolicy> listPolicies(boolean onlyActive) {
        return onlyActive ? policyRepo.findByActiveTrueOrderByCodeAsc() : policyRepo.findAllByOrderByCodeAsc();
    }

    @Transactional
    public LeavePolicy savePolicy(String actor, LeavePolicyDto dto) {
        LeavePolicy p = new LeavePolicy();
        p.setCode(dto.code().trim().toUpperCase(Locale.ROOT));
        p.setDisplayName(dto.displayName().trim());
        p.setAnnualQuota(dto.annualQuota());
        p.setCarryForwardMax(dto.carryForwardMax());
        p.setPaid(dto.paid());
        p.setRequiresDocument(dto.requiresDocument());
        p.setActive(dto.active());
        LeavePolicy saved = policyRepo.save(p);
        governance.audit(actor, "LEAVE_POLICY_SAVED", "LEAVE", saved.getCode(), "SUCCESS",
                saved.getDisplayName() + " quota=" + saved.getAnnualQuota());
        return saved;
    }

    public List<Holiday> listHolidays() {
        return holidayRepo.findAllByOrderByHolidayDateAsc();
    }

    @Transactional
    public Holiday saveHoliday(String actor, HolidayDto dto) {
        Holiday h = new Holiday();
        h.setHolidayDate(dto.holidayDate());
        h.setName(dto.name().trim());
        Holiday saved = holidayRepo.save(h);
        governance.audit(actor, "HOLIDAY_SAVED", "LEAVE", dto.holidayDate().toString(), "SUCCESS", saved.getName());
        return saved;
    }

    @Transactional
    public void deleteHoliday(String actor, LocalDate date) {
        if (!holidayRepo.existsById(date)) {
            throw new IllegalArgumentException("Holiday not found.");
        }
        holidayRepo.deleteById(date);
        governance.audit(actor, "HOLIDAY_DELETED", "LEAVE", date.toString(), "SUCCESS", "");
    }

    public List<LeaveBalanceView> getBalances(Integer employeeId, int year) {
        return policyRepo.findByActiveTrueOrderByCodeAsc().stream().map(p -> {
            int used = leaveRepo.sumWorkingDays(employeeId, p.getCode(), year, List.of("APPROVED"));
            int pending = leaveRepo.sumWorkingDays(employeeId, p.getCode(), year, List.of("PENDING_MANAGER", "PENDING_HR"));
            int adj = txRepo.sumAdjustments(employeeId, p.getCode(), year);
            int remaining = Math.max(0, p.getAnnualQuota() + adj - used - pending);
            return new LeaveBalanceView(p.getCode(), p.getDisplayName(), p.getAnnualQuota(), adj, used, pending, remaining);
        }).toList();
    }

    public List<Map<String, Object>> listBalanceTransactions(String role, Integer actorEmpId, Integer filterEmpId) {
        List<LeaveBalanceTx> list = ("ADMIN".equals(role) || "HR".equals(role)) && filterEmpId == null
                ? txRepo.findTop500ByOrderByIdDesc()
                : txRepo.findByEmployeeIdOrderByIdDesc(filterEmpId != null ? filterEmpId : actorEmpId);
        Map<Integer, String> names = employeeNames();
        return list.stream().map(tx -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", tx.getId());
            row.put("employeeId", tx.getEmployeeId());
            row.put("employeeName", names.getOrDefault(tx.getEmployeeId(), "#" + tx.getEmployeeId()));
            row.put("leaveType", tx.getLeaveType());
            row.put("leaveYear", tx.getLeaveYear());
            row.put("deltaDays", tx.getDeltaDays());
            row.put("txType", tx.getTxType());
            row.put("note", tx.getNote());
            row.put("createdBy", tx.getCreatedBy());
            row.put("createdAt", tx.getCreatedAt());
            return row;
        }).toList();
    }

    @Transactional
    public void adjustBalance(String actor, AdjustBalanceDto dto) {
        if (!Set.of("ACCRUAL", "CARRY_FORWARD", "MANUAL_ADJUSTMENT").contains(dto.txType())) {
            throw new IllegalArgumentException("Invalid transaction type.");
        }
        if (dto.deltaDays() == 0) {
            throw new IllegalArgumentException("Delta days must be non-zero.");
        }
        LeaveBalanceTx tx = new LeaveBalanceTx();
        tx.setEmployeeId(dto.employeeId());
        tx.setLeaveType(dto.leaveType().trim().toUpperCase(Locale.ROOT));
        tx.setLeaveYear(dto.year());
        tx.setDeltaDays(dto.deltaDays());
        tx.setTxType(dto.txType());
        tx.setNote(dto.note().trim());
        tx.setCreatedBy(actor);
        txRepo.save(tx);
        governance.audit(actor, "LEAVE_BALANCE_ADJUSTED", "LEAVE", "employee:" + dto.employeeId(),
                "SUCCESS", dto.leaveType() + " " + dto.deltaDays() + "d");
    }

    public List<Map<String, Object>> listRequests(String role, Integer actorEmpId, String status) {
        List<LeaveRequest> list;
        if ("ADMIN".equals(role) || "HR".equals(role)) {
            list = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
                    ? leaveRepo.findByStatusOrderByIdDesc(status.toUpperCase(Locale.ROOT))
                    : leaveRepo.findAllByOrderByIdDesc();
        } else if ("MANAGER".equals(role)) {
            list = leaveRepo.findByEmployeeIdOrManagerIdOrderByIdDesc(actorEmpId, actorEmpId);
            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                list = list.stream().filter(r -> status.equalsIgnoreCase(r.getStatus())).toList();
            }
        } else {
            list = leaveRepo.findByEmployeeIdOrderByIdDesc(actorEmpId);
            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                list = list.stream().filter(r -> status.equalsIgnoreCase(r.getStatus())).toList();
            }
        }
        Map<Integer, String> names = employeeNames();
        return list.stream().map(r -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("employeeId", r.getEmployeeId());
            m.put("employeeName", names.getOrDefault(r.getEmployeeId(), "#" + r.getEmployeeId()));
            m.put("managerId", r.getManagerId());
            m.put("startDate", r.getStartDate());
            m.put("endDate", r.getEndDate());
            m.put("workingDays", r.getWorkingDays());
            m.put("leaveType", r.getLeaveType());
            m.put("reason", r.getReason());
            m.put("attachmentPath", r.getAttachmentPath());
            m.put("status", r.getStatus());
            m.put("managerDecisionBy", r.getManagerDecisionBy());
            m.put("hrDecisionBy", r.getHrDecisionBy());
            m.put("decisionNote", r.getDecisionNote());
            m.put("createdAt", r.getCreatedAt());
            return m;
        }).toList();
    }

    @Transactional
    public LeaveRequest requestLeave(String actor, Integer employeeId, LeaveRequestDto dto) {
        if (dto.startDate().isAfter(dto.endDate())) {
            throw new IllegalArgumentException("Start date cannot be after end date.");
        }
        Set<LocalDate> holidays = holidayRepo.findByHolidayDateBetweenOrderByHolidayDateAsc(dto.startDate(), dto.endDate())
                .stream().map(Holiday::getHolidayDate).collect(Collectors.toSet());
        int workingDays = countWorkingDays(dto.startDate(), dto.endDate(), holidays);
        if (workingDays <= 0) {
            throw new IllegalArgumentException("Selected range contains only weekends or public holidays.");
        }
        if (leaveRepo.countOverlapping(employeeId, dto.startDate(), dto.endDate()) > 0) {
            throw new IllegalArgumentException("You already have an active or approved leave overlapping these dates.");
        }
        String code = dto.leaveType().trim().toUpperCase(Locale.ROOT);
        LeavePolicy policy = policyRepo.findById(code)
                .filter(LeavePolicy::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Active leave policy not found: " + code));
        if (policy.isRequiresDocument() && (dto.attachmentPath() == null || dto.attachmentPath().isBlank())) {
            throw new IllegalArgumentException(code + " leave requires a supporting document attachment.");
        }
        int usedOrPending = leaveRepo.sumWorkingDays(employeeId, code, dto.startDate().getYear(),
                List.of("PENDING_MANAGER", "PENDING_HR", "APPROVED"));
        int adjustments = txRepo.sumAdjustments(employeeId, code, dto.startDate().getYear());
        int available = Math.max(0, policy.getAnnualQuota() + adjustments - usedOrPending);
        if (workingDays > available) {
            throw new IllegalArgumentException("Insufficient " + code + " leave balance. Available: " + available + " days.");
        }

        HrProfile profile = profileRepo.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Assign an active manager before requesting leave."));
        Integer managerId = profile.getManagerId();
        if (managerId == null || managerId.equals(employeeId)) {
            throw new IllegalArgumentException("An active manager must be assigned before requesting leave.");
        }
        HrUser mgrUser = userRepo.findByEmployeeId(managerId)
                .orElseThrow(() -> new IllegalArgumentException("Assigned manager does not have an active MANAGER account."));
        if (!mgrUser.isActive() || !"MANAGER".equals(mgrUser.getRole())) {
            throw new IllegalArgumentException("Assigned manager does not have an active MANAGER account.");
        }

        LeaveRequest req = new LeaveRequest();
        req.setEmployeeId(employeeId);
        req.setManagerId(managerId);
        req.setStartDate(dto.startDate());
        req.setEndDate(dto.endDate());
        req.setWorkingDays(workingDays);
        req.setLeaveType(code);
        req.setReason(dto.reason().trim());
        req.setAttachmentPath(dto.attachmentPath() == null ? "" : dto.attachmentPath().trim());
        req.setStatus("PENDING_MANAGER");
        LeaveRequest saved = leaveRepo.save(req);

        governance.notifyEmployee(managerId, "ACTION", "New team leave request",
                "Employee #" + employeeId + " requested " + workingDays + " day(s) of " + code + " leave.", "leave");
        governance.audit(actor, "LEAVE_REQUESTED", "LEAVE", "employee:" + employeeId,
                "SUCCESS", code + " " + dto.startDate() + ".." + dto.endDate());
        return saved;
    }

    @Transactional
    public void decideLeave(String actor, String role, Integer actorEmpId, Integer requestId, LeaveDecisionDto dto) {
        if (!dto.approve() && (dto.note() == null || dto.note().isBlank())) {
            throw new IllegalArgumentException("A rejection reason is required.");
        }
        LeaveRequest req = leaveRepo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Leave request not found."));
        String note = dto.note() == null ? "" : dto.note().trim();

        if ("MANAGER".equals(role)) {
            if (!"PENDING_MANAGER".equals(req.getStatus())
                    || !req.getManagerId().equals(actorEmpId)
                    || req.getEmployeeId().equals(actorEmpId)) {
                throw new IllegalArgumentException("Request is not awaiting your manager approval.");
            }
            req.setStatus(dto.approve() ? "PENDING_HR" : "REJECTED_MANAGER");
            req.setManagerDecisionBy(actor);
        } else {
            if (!"PENDING_HR".equals(req.getStatus())
                    || (actorEmpId != null && req.getEmployeeId().equals(actorEmpId))
                    || actor.equals(req.getManagerDecisionBy())) {
                throw new IllegalArgumentException("Request is not awaiting final HR approval.");
            }
            req.setStatus(dto.approve() ? "APPROVED" : "REJECTED_HR");
            req.setHrDecisionBy(actor);
        }
        req.setDecisionNote(note);
        leaveRepo.save(req);

        if ("PENDING_HR".equals(req.getStatus())) {
            governance.notifyRole("HR", "ACTION", "Leave awaiting HR approval",
                    "Leave request #" + requestId + " needs final HR decision.", "leave");
        } else if ("APPROVED".equals(req.getStatus())) {
            LeaveBalanceTx tx = new LeaveBalanceTx();
            tx.setEmployeeId(req.getEmployeeId());
            tx.setLeaveType(req.getLeaveType());
            tx.setLeaveYear(req.getStartDate().getYear());
            tx.setDeltaDays(-req.getWorkingDays());
            tx.setTxType("LEAVE_APPROVED");
            tx.setNote("Approved request #" + requestId);
            tx.setCreatedBy(actor);
            txRepo.save(tx);
            governance.notifyEmployee(req.getEmployeeId(), "OK", "Leave request approved",
                    "Your " + req.getLeaveType() + " leave request #" + requestId + " was approved.", "leave");
        } else {
            governance.notifyEmployee(req.getEmployeeId(), "WARN", "Leave request rejected",
                    "Your leave request #" + requestId + " was rejected.", "leave");
        }
        governance.audit(actor, "LEAVE_" + req.getStatus(), "LEAVE", "request:" + requestId, "SUCCESS", note);
    }

    @Transactional
    public void cancelLeave(String actor, Integer employeeId, Integer requestId) {
        LeaveRequest req = leaveRepo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Leave request not found."));
        if (!req.getEmployeeId().equals(employeeId)
                || !Set.of("PENDING_MANAGER", "PENDING_HR").contains(req.getStatus())) {
            throw new IllegalArgumentException("Only your own pending leave requests can be cancelled.");
        }
        req.setStatus("CANCELLED");
        leaveRepo.save(req);
        governance.audit(actor, "LEAVE_CANCELLED", "LEAVE", "request:" + requestId, "SUCCESS", "");
    }

    public List<Map<String, Object>> listAttendance(String role, Integer actorEmpId, LocalDate from, LocalDate to) {
        List<AttendanceRecord> list = ("ADMIN".equals(role) || "HR".equals(role))
                ? attRepo.findByWorkDateBetweenOrderByWorkDateDescIdDesc(from, to)
                : attRepo.findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(actorEmpId, from, to);
        Map<Integer, String> names = employeeNames();
        return list.stream().map(a -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", a.getId());
            m.put("employeeId", a.getEmployeeId());
            m.put("employeeName", names.getOrDefault(a.getEmployeeId(), "#" + a.getEmployeeId()));
            m.put("workDate", a.getWorkDate());
            m.put("checkIn", a.getCheckIn());
            m.put("checkOut", a.getCheckOut());
            m.put("workedHours", BigDecimal.valueOf(a.getWorkedMinutes() / 60.0).setScale(2, RoundingMode.HALF_UP));
            m.put("lateMinutes", a.getLateMinutes());
            m.put("overtimeMinutes", a.getOvertimeMinutes());
            m.put("status", a.getStatus());
            m.put("notes", a.getNotes());
            return m;
        }).toList();
    }

    public List<Map<String, Object>> monthlyAttendanceSummary(int year, int month) {
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());
        List<AttendanceRecord> records = attRepo.findByWorkDateBetweenOrderByWorkDateDescIdDesc(start, end);
        Map<Integer, List<AttendanceRecord>> byEmp = records.stream()
                .collect(Collectors.groupingBy(AttendanceRecord::getEmployeeId));
        return empRepo.findByDeletedAtIsNullOrderByIdAsc().stream().map(e -> {
            List<AttendanceRecord> list = byEmp.getOrDefault(e.getId(), List.of());
            int totalMins = list.stream().mapToInt(AttendanceRecord::getWorkedMinutes).sum();
            int otMins = list.stream().mapToInt(AttendanceRecord::getOvertimeMinutes).sum();
            long lateDays = list.stream().filter(a -> a.getLateMinutes() > 0).count();
            long missed = list.stream().filter(a -> "MISSED_CHECKOUT".equals(a.getStatus())).count();
            Map<String, Object> m = new HashMap<>();
            m.put("employeeId", e.getId());
            m.put("employeeCode", e.getEmployeeCode());
            m.put("employeeName", e.fullName());
            m.put("daysLogged", list.size());
            m.put("lateDays", lateDays);
            m.put("missedCheckouts", missed);
            m.put("totalWorkedHours", BigDecimal.valueOf(totalMins / 60.0).setScale(2, RoundingMode.HALF_UP));
            m.put("totalOvertimeHours", BigDecimal.valueOf(otMins / 60.0).setScale(2, RoundingMode.HALF_UP));
            return m;
        }).toList();
    }

    public List<WorkShift> listShifts() {
        return shiftRepo.findAll();
    }

    @Transactional
    public WorkShift updateShift(String actor, Integer id, ShiftDto dto) {
        WorkShift s = shiftRepo.findById(id).orElseThrow(() -> new IllegalArgumentException("Work shift not found."));
        LocalTime start = LocalTime.parse(dto.startTime().trim());
        LocalTime end = LocalTime.parse(dto.endTime().trim());
        if (!dto.overnight() && !end.isAfter(start)) {
            throw new IllegalArgumentException("End time must be after start time unless overnight shift is enabled.");
        }
        s.setName(dto.name().trim());
        s.setStartTime(start);
        s.setEndTime(end);
        s.setGraceMinutes(dto.graceMinutes());
        s.setBreakMinutes(dto.breakMinutes());
        s.setStandardMinutes(dto.standardMinutes());
        s.setOvernight(dto.overnight());
        WorkShift saved = shiftRepo.save(s);
        governance.audit(actor, "WORK_SHIFT_UPDATED", "ATTENDANCE", "shift:" + id, "SUCCESS", saved.getName());
        return saved;
    }

    @Transactional
    public AttendanceRecord checkIn(String actor, Integer employeeId) {
        LocalDate today = LocalDate.now();
        if (attRepo.findByEmployeeIdAndWorkDate(employeeId, today).isPresent()) {
            throw new IllegalArgumentException("You have already checked in today.");
        }
        WorkShift shift = defaultShift();
        LocalDateTime now = LocalDateTime.now();
        ShiftEvaluation eval = evaluateShift(now, null, shift.getStartTime(),
                shift.getGraceMinutes(), shift.getBreakMinutes(), shift.getStandardMinutes());
        AttendanceRecord rec = new AttendanceRecord();
        rec.setEmployeeId(employeeId);
        rec.setWorkDate(today);
        rec.setCheckIn(now);
        rec.setLateMinutes(eval.lateMinutes());
        rec.setStatus(eval.status());
        AttendanceRecord saved = attRepo.save(rec);
        governance.audit(actor, "CHECK_IN", "ATTENDANCE", "employee:" + employeeId, "SUCCESS", eval.status());
        return saved;
    }

    @Transactional
    public AttendanceRecord checkOut(String actor, Integer employeeId) {
        AttendanceRecord rec = attRepo.findByEmployeeIdAndWorkDate(employeeId, LocalDate.now())
                .filter(a -> a.getCheckOut() == null)
                .orElseThrow(() -> new IllegalArgumentException("There is no open check-in for today."));
        WorkShift shift = defaultShift();
        LocalDateTime now = LocalDateTime.now();
        ShiftEvaluation eval = evaluateShift(rec.getCheckIn(), now, shift.getStartTime(),
                shift.getGraceMinutes(), shift.getBreakMinutes(), shift.getStandardMinutes());
        rec.setCheckOut(now);
        rec.setWorkedMinutes(eval.workedMinutes());
        rec.setOvertimeMinutes(eval.overtimeMinutes());
        rec.setLateMinutes(eval.lateMinutes());
        rec.setStatus(eval.status());
        AttendanceRecord saved = attRepo.save(rec);
        governance.audit(actor, "CHECK_OUT", "ATTENDANCE", "employee:" + employeeId,
                "SUCCESS", "worked=" + eval.workedMinutes() + "m");
        return saved;
    }

    @Transactional
    public int flagMissedCheckouts(String actor) {
        List<AttendanceRecord> openPast = attRepo.findByWorkDateBeforeAndCheckOutIsNull(LocalDate.now());
        int count = 0;
        for (AttendanceRecord rec : openPast) {
            if (!"MISSED_CHECKOUT".equals(rec.getStatus())) {
                rec.setStatus("MISSED_CHECKOUT");
                attRepo.save(rec);
                count++;
            }
        }
        governance.audit(actor, "ATTENDANCE_MISSED_FLAGGED", "ATTENDANCE", "batch",
                "SUCCESS", "flagged=" + count);
        return count;
    }

    @Transactional
    public AttendanceRecord correctAttendance(String actor, Integer id, AttendanceCorrectionDto dto) {
        if (dto.checkOut() != null && dto.checkOut().isBefore(dto.checkIn())) {
            throw new IllegalArgumentException("Check-out cannot be before check-in.");
        }
        AttendanceRecord rec = attRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Attendance record not found."));
        WorkShift shift = defaultShift();
        ShiftEvaluation eval = evaluateShift(dto.checkIn(), dto.checkOut(), shift.getStartTime(),
                shift.getGraceMinutes(), shift.getBreakMinutes(), shift.getStandardMinutes());
        rec.setWorkDate(dto.checkIn().toLocalDate());
        rec.setCheckIn(dto.checkIn());
        rec.setCheckOut(dto.checkOut());
        rec.setWorkedMinutes(eval.workedMinutes());
        rec.setOvertimeMinutes(eval.overtimeMinutes());
        rec.setLateMinutes(eval.lateMinutes());
        rec.setStatus(eval.status());
        rec.setNotes(dto.notes().trim());
        AttendanceRecord saved = attRepo.save(rec);
        governance.audit(actor, "ATTENDANCE_CORRECTED", "ATTENDANCE", "attendance:" + id,
                "SUCCESS", dto.notes().trim());
        return saved;
    }

    private WorkShift defaultShift() {
        return shiftRepo.findFirstByOrderByIdAsc().orElseGet(() -> {
            WorkShift ws = new WorkShift();
            ws.setName("Standard Day");
            ws.setStartTime(LocalTime.of(9, 0));
            ws.setEndTime(LocalTime.of(17, 0));
            ws.setGraceMinutes(15);
            ws.setBreakMinutes(60);
            ws.setStandardMinutes(480);
            return ws;
        });
    }

    private Map<Integer, String> employeeNames() {
        return empRepo.findAll().stream().collect(Collectors.toMap(Employee::getId, Employee::fullName));
    }
}
