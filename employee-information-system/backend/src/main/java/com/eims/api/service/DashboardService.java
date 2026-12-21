package com.eims.api.service;

import com.eims.api.dto.Dtos.ChartPoint;
import com.eims.api.dto.Dtos.DashboardResponse;
import com.eims.api.dto.Dtos.NotificationAlert;
import com.eims.api.entity.Department;
import com.eims.api.entity.Employee;
import com.eims.api.entity.HrProfile;
import com.eims.api.entity.LeavePolicy;
import com.eims.api.entity.PayrollEntry;
import com.eims.api.entity.PayrollRun;
import com.eims.api.repository.AccountRequestRepository;
import com.eims.api.repository.AttendanceRepository;
import com.eims.api.repository.DepartmentRepository;
import com.eims.api.repository.EmployeeDocumentRepository;
import com.eims.api.repository.EmployeeRepository;
import com.eims.api.repository.HrProfileRepository;
import com.eims.api.repository.LeavePolicyRepository;
import com.eims.api.repository.LeaveRequestRepository;
import com.eims.api.repository.NotificationRepository;
import com.eims.api.repository.PayrollEntryRepository;
import com.eims.api.repository.PayrollRunRepository;
import com.eims.api.repository.PerformanceReviewRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {
    private final EmployeeRepository empRepo;
    private final HrProfileRepository profileRepo;
    private final DepartmentRepository deptRepo;
    private final LeaveRequestRepository leaveRepo;
    private final LeavePolicyRepository policyRepo;
    private final AttendanceRepository attRepo;
    private final EmployeeDocumentRepository docRepo;
    private final AccountRequestRepository accReqRepo;
    private final NotificationRepository notifRepo;
    private final PerformanceReviewRepository reviewRepo;
    private final PayrollEntryRepository payrollEntryRepo;
    private final PayrollRunRepository payrollRunRepo;
    private final GovernanceService governance;

    public DashboardService(
            EmployeeRepository empRepo, HrProfileRepository profileRepo, DepartmentRepository deptRepo,
            LeaveRequestRepository leaveRepo, LeavePolicyRepository policyRepo,
            AttendanceRepository attRepo, EmployeeDocumentRepository docRepo,
            AccountRequestRepository accReqRepo, NotificationRepository notifRepo,
            PerformanceReviewRepository reviewRepo, PayrollEntryRepository payrollEntryRepo,
            PayrollRunRepository payrollRunRepo, GovernanceService governance) {
        this.empRepo = empRepo;
        this.profileRepo = profileRepo;
        this.deptRepo = deptRepo;
        this.leaveRepo = leaveRepo;
        this.policyRepo = policyRepo;
        this.attRepo = attRepo;
        this.docRepo = docRepo;
        this.accReqRepo = accReqRepo;
        this.notifRepo = notifRepo;
        this.reviewRepo = reviewRepo;
        this.payrollEntryRepo = payrollEntryRepo;
        this.payrollRunRepo = payrollRunRepo;
        this.governance = governance;
    }

    public DashboardResponse load(String username, String role, Integer employeeId, String deptFilter) {
        String currency = governance.loadPayrollPolicy().currencySymbol();
        int unread = (int) notifRepo.countByRecipientUsernameAndReadFalse(username);
        LocalDate today = LocalDate.now();
        List<NotificationAlert> alerts = buildAlerts(username, role, employeeId, today, unread);

        if ("ADMIN".equals(role) || "HR".equals(role)) {
            boolean hasFilter = deptFilter != null && !deptFilter.isBlank() && !"ALL".equalsIgnoreCase(deptFilter);
            List<Employee> activeEmps = empRepo.findByDeletedAtIsNullOrderByIdAsc();
            Map<Integer, HrProfile> profiles = profileRepo.findAll().stream()
                    .collect(Collectors.toMap(HrProfile::getEmployeeId, p -> p));
            Map<Integer, Department> depts = deptRepo.findAll().stream()
                    .collect(Collectors.toMap(Department::getId, d -> d));

            Map<String, Integer> byDept = new LinkedHashMap<>();
            int filteredTotal = 0;
            int filteredActive = 0;
            BigDecimal payrollSum = BigDecimal.ZERO;
            for (Employee e : activeEmps) {
                HrProfile p = profiles.get(e.getId());
                String dName = resolveDept(p, depts);
                byDept.merge(dName, 1, Integer::sum);
                if (!hasFilter || dName.equalsIgnoreCase(deptFilter)) {
                    filteredTotal++;
                    if (p == null || "ACTIVE".equals(p.getEmploymentStatus())) {
                        filteredActive++;
                    }
                    payrollSum = payrollSum.add(e.getSalary());
                }
            }
            List<ChartPoint> chart = byDept.entrySet().stream()
                    .map(en -> new ChartPoint(en.getKey(), en.getValue())).toList();

            return new DashboardResponse(
                    hasFilter ? "Department: " + deptFilter : "Organization Overview",
                    filteredTotal,
                    filteredActive,
                    (int) leaveRepo.countOnLeaveOn(today),
                    (int) deptRepo.countByActiveTrue(),
                    (int) leaveRepo.countByStatusIn(List.of("PENDING_MANAGER", "PENDING_HR")),
                    (int) attRepo.countByWorkDate(today),
                    payrollSum,
                    (int) docRepo.countByExpiryDateIsNotNullAndExpiryDateLessThanEqual(today.plusDays(30)),
                    unread,
                    currency,
                    chart,
                    alerts);
        }

        if ("MANAGER".equals(role) && employeeId != null) {
            List<HrProfile> team = profileRepo.findByManagerId(employeeId);
            Map<String, Integer> statusCounts = new LinkedHashMap<>();
            for (HrProfile hp : team) {
                statusCounts.merge(hp.getEmploymentStatus(), 1, Integer::sum);
            }
            List<ChartPoint> chart = statusCounts.entrySet().stream()
                    .map(en -> new ChartPoint(en.getKey(), en.getValue())).toList();
            return new DashboardResponse(
                    "Team Overview",
                    team.size(), team.size(), 0, 1,
                    (int) leaveRepo.countByManagerIdAndStatus(employeeId, "PENDING_MANAGER"),
                    0, BigDecimal.ZERO, 0, unread, currency, chart, alerts);
        }

        int empId = employeeId == null ? -1 : employeeId;
        int monthDays = attRepo.findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(
                empId, today.withDayOfMonth(1), today).size();
        int pendingLeave = (int) leaveRepo.countByEmployeeIdAndStatusIn(empId, List.of("PENDING_MANAGER", "PENDING_HR"));
        int checkedIn = (int) attRepo.countByEmployeeIdAndWorkDate(empId, today);

        Map<Integer, PayrollRun> runs = payrollRunRepo.findAll().stream()
                .collect(Collectors.toMap(PayrollRun::getId, r -> r));
        BigDecimal latestNet = payrollEntryRepo.findByEmployeeIdOrderByIdDesc(empId).stream()
                .filter(pe -> runs.containsKey(pe.getRunId()) && "FINALIZED".equals(runs.get(pe.getRunId()).getStatus()))
                .map(PayrollEntry::getNetPay)
                .findFirst().orElse(BigDecimal.ZERO);

        List<ChartPoint> leaveChart = new ArrayList<>();
        for (LeavePolicy pol : policyRepo.findByActiveTrueOrderByCodeAsc()) {
            int used = leaveRepo.sumWorkingDays(empId, pol.getCode(), today.getYear(), List.of("APPROVED"));
            leaveChart.add(new ChartPoint(pol.getDisplayName(), Math.max(0, pol.getAnnualQuota() - used)));
        }

        return new DashboardResponse(
                "Personal Workspace",
                1, monthDays, 0, 0, pendingLeave, checkedIn, latestNet,
                (int) docRepo.countByEmployeeIdAndExpiryDateIsNotNullAndExpiryDateLessThanEqual(empId, today.plusDays(30)),
                unread, currency, leaveChart, alerts);
    }

    private List<NotificationAlert> buildAlerts(String username, String role, Integer employeeId,
                                                LocalDate today, int unread) {
        List<NotificationAlert> alerts = new ArrayList<>();
        if ("MANAGER".equals(role) && employeeId != null) {
            long cnt = leaveRepo.countByManagerIdAndStatus(employeeId, "PENDING_MANAGER");
            if (cnt > 0) alerts.add(new NotificationAlert("ACTION", "Leave awaiting your approval",
                    cnt + " team leave request(s) need manager review."));
        }
        if ("ADMIN".equals(role) || "HR".equals(role)) {
            long hrPending = leaveRepo.countByStatusIn(List.of("PENDING_HR"));
            if (hrPending > 0) alerts.add(new NotificationAlert("ACTION", "Leave awaiting HR approval",
                    hrPending + " request(s) need final HR approval."));
            long expDocs = docRepo.countByExpiryDateIsNotNullAndExpiryDateLessThanEqual(today.plusDays(30));
            if (expDocs > 0) alerts.add(new NotificationAlert("WARN", "Expiring employee documents",
                    expDocs + " document(s) expired or expiring within 30 days."));
        }
        if ("ADMIN".equals(role)) {
            long accReqs = accReqRepo.countByStatus("PENDING");
            if (accReqs > 0) alerts.add(new NotificationAlert("ACTION", "Pending account registrations",
                    accReqs + " employee registration(s) awaiting admin approval."));
        }
        if (employeeId != null) {
            if (attRepo.findByEmployeeIdAndWorkDate(employeeId, today)
                    .filter(a -> a.getCheckOut() == null).isPresent()) {
                alerts.add(new NotificationAlert("INFO", "Open attendance session",
                        "You are checked in today. Remember to check out before leaving."));
            }
            long pendingRev = reviewRepo.countByEmployeeIdAndStatus(employeeId, "SUBMITTED");
            if (pendingRev > 0) alerts.add(new NotificationAlert("ACTION", "Performance review",
                    pendingRev + " submitted review(s) awaiting your acknowledgement."));
        }
        if (unread > 0) {
            alerts.add(new NotificationAlert("INFO", "Unread notifications",
                    "You have " + unread + " unread notification(s)."));
        }
        if (alerts.isEmpty()) {
            alerts.add(new NotificationAlert("OK", "All caught up", "No pending actions right now."));
        }
        return alerts;
    }

    private static String resolveDept(HrProfile p, Map<Integer, Department> depts) {
        if (p == null) return "Unassigned";
        if (p.getDepartmentId() != null && depts.containsKey(p.getDepartmentId())) {
            return depts.get(p.getDepartmentId()).getName();
        }
        return (p.getDepartment() == null || p.getDepartment().isBlank()) ? "Unassigned" : p.getDepartment();
    }
}
