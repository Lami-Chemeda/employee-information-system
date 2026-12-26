package com.eims.api.service;

import com.eims.api.dto.Dtos.DepartmentRequest;
import com.eims.api.dto.Dtos.DepartmentView;
import com.eims.api.dto.Dtos.EmployeeRequest;
import com.eims.api.dto.Dtos.EmployeeView;
import com.eims.api.dto.Dtos.OffboardRequest;
import com.eims.api.dto.Dtos.OnboardingTaskRequest;
import com.eims.api.dto.Dtos.ProfileRequest;
import com.eims.api.dto.Dtos.SalaryRevisionRequest;
import com.eims.api.entity.Department;
import com.eims.api.entity.Employee;
import com.eims.api.entity.HrProfile;
import com.eims.api.entity.OnboardingTask;
import com.eims.api.entity.SalaryHistory;
import com.eims.api.repository.AttendanceRepository;
import com.eims.api.repository.DepartmentRepository;
import com.eims.api.repository.EmployeeDocumentRepository;
import com.eims.api.repository.EmployeeRepository;
import com.eims.api.repository.HrProfileRepository;
import com.eims.api.repository.HrUserRepository;
import com.eims.api.repository.LeaveRequestRepository;
import com.eims.api.repository.OnboardingTaskRepository;
import com.eims.api.repository.PayrollEntryRepository;
import com.eims.api.repository.PerformanceReviewRepository;
import com.eims.api.repository.SalaryHistoryRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeAndDeptService {
    private static final Set<String> CONTRACTS = Set.of("FULL_TIME", "PART_TIME", "CONTRACT", "INTERN");
    private static final Set<String> STATUSES = Set.of("ACTIVE", "INACTIVE", "ON_LEAVE", "TERMINATED");

    private final EmployeeRepository empRepo;
    private final HrProfileRepository profileRepo;
    private final DepartmentRepository deptRepo;
    private final HrUserRepository userRepo;
    private final SalaryHistoryRepository salaryHistoryRepo;
    private final AttendanceRepository attendanceRepo;
    private final LeaveRequestRepository leaveRepo;
    private final PayrollEntryRepository payrollEntryRepo;
    private final PerformanceReviewRepository reviewRepo;
    private final EmployeeDocumentRepository docRepo;
    private final OnboardingTaskRepository onboardingRepo;
    private final GovernanceService governance;

    public EmployeeAndDeptService(
            EmployeeRepository empRepo, HrProfileRepository profileRepo, DepartmentRepository deptRepo,
            HrUserRepository userRepo, SalaryHistoryRepository salaryHistoryRepo,
            AttendanceRepository attendanceRepo, LeaveRequestRepository leaveRepo,
            PayrollEntryRepository payrollEntryRepo, PerformanceReviewRepository reviewRepo,
            EmployeeDocumentRepository docRepo, OnboardingTaskRepository onboardingRepo,
            GovernanceService governance) {
        this.empRepo = empRepo;
        this.profileRepo = profileRepo;
        this.deptRepo = deptRepo;
        this.userRepo = userRepo;
        this.salaryHistoryRepo = salaryHistoryRepo;
        this.attendanceRepo = attendanceRepo;
        this.leaveRepo = leaveRepo;
        this.payrollEntryRepo = payrollEntryRepo;
        this.reviewRepo = reviewRepo;
        this.docRepo = docRepo;
        this.onboardingRepo = onboardingRepo;
        this.governance = governance;
    }

    public List<EmployeeView> listEmployees(boolean includeTerminated) {
        List<Employee> list = includeTerminated ? empRepo.findAllByOrderByIdAsc() : empRepo.findByDeletedAtIsNullOrderByIdAsc();
        Map<Integer, HrProfile> profiles = profileRepo.findAll().stream()
                .collect(Collectors.toMap(HrProfile::getEmployeeId, p -> p));
        Map<Integer, Department> depts = deptRepo.findAll().stream()
                .collect(Collectors.toMap(Department::getId, d -> d));
        Map<Integer, String> names = empRepo.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Employee::fullName));

        return list.stream().map(e -> toView(e, profiles.get(e.getId()), depts, names)).toList();
    }

    public EmployeeView getEmployee(Integer employeeId) {
        Employee e = empRepo.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found."));
        HrProfile p = profileRepo.findById(employeeId).orElse(null);
        Map<Integer, Department> depts = deptRepo.findAll().stream()
                .collect(Collectors.toMap(Department::getId, d -> d));
        Map<Integer, String> names = empRepo.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Employee::fullName));
        return toView(e, p, depts, names);
    }

    @Transactional
    public EmployeeView saveEmployee(String actor, Integer id, EmployeeRequest req) {
        String contract = req.contractType().trim().toUpperCase(Locale.ROOT);
        if (!CONTRACTS.contains(contract)) {
            throw new IllegalArgumentException("Invalid contract type.");
        }
        int age = resolveAge(req.dateOfBirth(), req.age());
        Employee emp = id == null ? new Employee() : empRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found."));
        BigDecimal prevSalary = emp.getSalary();

        if (req.employeeCode() != null && !req.employeeCode().isBlank()) {
            emp.setEmployeeCode(req.employeeCode().trim().toUpperCase(Locale.ROOT));
        }
        emp.setFirstName(req.firstName().trim());
        emp.setLastName(req.lastName().trim());
        emp.setCity(req.city().trim());
        emp.setAddress(req.address() == null ? "" : req.address().trim());
        emp.setPhone(req.phone().trim());
        emp.setSalary(req.salary());
        emp.setDateOfBirth(req.dateOfBirth());
        emp.setAge(age);
        emp.setSex(req.sex().trim().toUpperCase(Locale.ROOT));
        emp.setContractType(contract);
        emp.setEmergencyContactName(req.emergencyContactName() == null ? "" : req.emergencyContactName().trim());
        emp.setEmergencyContactPhone(req.emergencyContactPhone() == null ? "" : req.emergencyContactPhone().trim());
        emp.setPhotoPath(req.photoPath() == null ? "" : req.photoPath().trim());

        Employee saved = empRepo.save(emp);
        if (saved.getEmployeeCode() == null || saved.getEmployeeCode().isBlank()) {
            saved.setEmployeeCode(String.format("EMP-%04d", saved.getId()));
            saved = empRepo.save(saved);
        }
        if (id != null && prevSalary != null && prevSalary.compareTo(saved.getSalary()) != 0) {
            recordSalaryHistory(saved.getId(), prevSalary, saved.getSalary(),
                    LocalDate.now(), "Employee record salary update", actor);
        }
        if (id == null) {
            seedDefaultOnboarding(saved.getId());
        }
        if (req.email() != null && !req.email().isBlank()) {
            Integer savedId = saved.getId();
            HrProfile profile = profileRepo.findById(savedId).orElseGet(() -> {
                HrProfile createdProfile = new HrProfile();
                createdProfile.setEmployeeId(savedId);
                return createdProfile;
            });
            profile.setEmail(req.email().trim());
            profileRepo.save(profile);
        }
        governance.audit(actor, id == null ? "EMPLOYEE_CREATED" : "EMPLOYEE_UPDATED", "EMPLOYEES",
                "employee:" + saved.getId(), "SUCCESS", saved.fullName());
        return getEmployee(saved.getId());
    }

    @Transactional
    public EmployeeView saveProfile(String actor, Integer employeeId, ProfileRequest req) {
        if (!empRepo.existsById(employeeId)) {
            throw new IllegalArgumentException("Employee not found.");
        }
        String status = req.employmentStatus().trim().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(status)) {
            throw new IllegalArgumentException("Invalid employment status.");
        }
        if (req.managerId() != null) {
            if (req.managerId().equals(employeeId)) {
                throw new IllegalArgumentException("An employee cannot be their own manager.");
            }
            var mgrUser = userRepo.findByEmployeeId(req.managerId())
                    .orElseThrow(() -> new IllegalArgumentException("Manager must have an active MANAGER account."));
            if (!mgrUser.isActive() || !"MANAGER".equals(mgrUser.getRole())) {
                throw new IllegalArgumentException("Manager must have an active MANAGER account.");
            }
        }
        if (req.hireDate() != null && req.probationEndDate() != null && req.probationEndDate().isBefore(req.hireDate())) {
            throw new IllegalArgumentException("Probation end date cannot be before hire date.");
        }
        String deptName = req.departmentName() == null ? "" : req.departmentName().trim();
        if (req.departmentId() != null) {
            Department dept = deptRepo.findById(req.departmentId())
                    .orElseThrow(() -> new IllegalArgumentException("Selected department does not exist."));
            deptName = dept.getName();
        }
        HrProfile p = profileRepo.findById(employeeId).orElseGet(() -> {
            HrProfile hp = new HrProfile();
            hp.setEmployeeId(employeeId);
            return hp;
        });
        p.setJobTitle(req.jobTitle() == null ? "" : req.jobTitle().trim());
        p.setDepartmentId(req.departmentId());
        p.setDepartment(deptName);
        p.setHireDate(req.hireDate());
        p.setProbationEndDate(req.probationEndDate());
        p.setEmploymentStatus(status);
        p.setEmail(req.email() == null ? "" : req.email().trim());
        p.setManagerId(req.managerId());
        p.setBankAccount(req.bankAccount() == null ? "" : req.bankAccount().trim());
        p.setTinNumber(req.tinNumber() == null ? "" : req.tinNumber().trim());
        profileRepo.save(p);
        governance.audit(actor, "PROFILE_UPDATED", "EMPLOYEES", "employee:" + employeeId,
                "SUCCESS", p.getJobTitle() + " / " + deptName + " / " + status);
        return getEmployee(employeeId);
    }

    @Transactional
    public void reviseSalary(String actor, Integer employeeId, SalaryRevisionRequest req) {
        Employee emp = empRepo.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found."));
        if (emp.getDeletedAt() != null) {
            throw new IllegalArgumentException("Cannot revise salary for offboarded employee.");
        }
        if (emp.getSalary().compareTo(req.newSalary()) == 0) {
            throw new IllegalArgumentException("New salary matches current salary.");
        }
        BigDecimal prev = emp.getSalary();
        emp.setSalary(req.newSalary());
        empRepo.save(emp);
        recordSalaryHistory(employeeId, prev, req.newSalary(), req.effectiveDate(), req.reason().trim(), actor);
        governance.notifyEmployee(employeeId, "INFO", "Compensation updated",
                "Your base salary was revised effective " + req.effectiveDate() + ".", "profile");
        governance.audit(actor, "SALARY_REVISED", "PAYROLL", "employee:" + employeeId,
                "SUCCESS", prev + " -> " + req.newSalary() + " (" + req.reason().trim() + ")");
    }

    public List<SalaryHistory> listSalaryHistory(Integer employeeId) {
        return employeeId == null
                ? salaryHistoryRepo.findTop500ByOrderByIdDesc()
                : salaryHistoryRepo.findByEmployeeIdOrderByIdDesc(employeeId);
    }

    @Transactional
    public void offboardEmployee(String actor, Integer actorEmployeeId, Integer employeeId, OffboardRequest req) {
        if (actorEmployeeId != null && actorEmployeeId.equals(employeeId)) {
            throw new IllegalArgumentException("You cannot offboard your own account.");
        }
        Employee emp = empRepo.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found."));
        if (emp.getDeletedAt() != null) {
            throw new IllegalArgumentException("Employee is already offboarded.");
        }
        emp.setDeletedAt(Instant.now());
        empRepo.save(emp);

        HrProfile p = profileRepo.findById(employeeId).orElseGet(() -> {
            HrProfile hp = new HrProfile();
            hp.setEmployeeId(employeeId);
            return hp;
        });
        p.setEmploymentStatus("TERMINATED");
        p.setTerminationDate(req.terminationDate());
        p.setTerminationReason(req.reason().trim());
        profileRepo.save(p);

        userRepo.findByEmployeeId(employeeId).ifPresent(u -> {
            u.setActive(false);
            userRepo.save(u);
        });
        governance.audit(actor, "EMPLOYEE_OFFBOARDED", "EMPLOYEES", "employee:" + employeeId,
                "SUCCESS", req.terminationDate() + ": " + req.reason().trim());
    }

    @Transactional
    public void deleteEmployee(String actor, Integer employeeId) {
        if (!empRepo.existsById(employeeId)) {
            throw new IllegalArgumentException("Employee not found.");
        }
        if (attendanceRepo.countByEmployeeId(employeeId) > 0
                || !leaveRepo.findByEmployeeIdOrderByIdDesc(employeeId).isEmpty()
                || payrollEntryRepo.existsByEmployeeId(employeeId)
                || salaryHistoryRepo.existsByEmployeeId(employeeId)
                || reviewRepo.existsByEmployeeId(employeeId)
                || docRepo.existsByEmployeeId(employeeId)
                || userRepo.existsByEmployeeId(employeeId)) {
            throw new IllegalArgumentException(
                    "Cannot permanently delete employee #" + employeeId
                            + " because historical or account records exist. Use Offboard instead.");
        }
        profileRepo.deleteById(employeeId);
        empRepo.deleteById(employeeId);
        governance.audit(actor, "EMPLOYEE_DELETED", "EMPLOYEES", "employee:" + employeeId, "SUCCESS", "Hard delete");
    }

    public List<DepartmentView> listDepartments() {
        List<Department> depts = deptRepo.findAllByOrderByNameAsc();
        List<Employee> activeEmps = empRepo.findByDeletedAtIsNullOrderByIdAsc();
        Map<Integer, HrProfile> profiles = profileRepo.findAll().stream()
                .collect(Collectors.toMap(HrProfile::getEmployeeId, p -> p));
        Map<Integer, String> names = empRepo.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Employee::fullName));

        return depts.stream().map(d -> {
            long count = 0;
            BigDecimal sum = BigDecimal.ZERO;
            for (Employee e : activeEmps) {
                HrProfile p = profiles.get(e.getId());
                if (p != null && (d.getId().equals(p.getDepartmentId())
                        || (p.getDepartmentId() == null && d.getName().equalsIgnoreCase(p.getDepartment())))) {
                    count++;
                    sum = sum.add(e.getSalary());
                }
            }
            return new DepartmentView(
                    d.getId(), d.getCode(), d.getName(), d.getDescription(), d.getLocation(),
                    d.getBudget(), d.getHeadEmployeeId(),
                    d.getHeadEmployeeId() == null ? "" : names.getOrDefault(d.getHeadEmployeeId(), ""),
                    count, sum, d.isActive());
        }).toList();
    }

    @Transactional
    public Department saveDepartment(String actor, Integer id, DepartmentRequest req) {
        Department d = id == null ? new Department() : deptRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Department not found."));
        d.setCode(req.code().trim().toUpperCase(Locale.ROOT));
        d.setName(req.name().trim());
        d.setDescription(req.description() == null ? "" : req.description().trim());
        d.setLocation(req.location() == null ? "" : req.location().trim());
        d.setBudget(req.budget());
        d.setHeadEmployeeId(req.headEmployeeId());
        d.setActive(req.active());
        Department saved = deptRepo.save(d);
        governance.audit(actor, id == null ? "DEPARTMENT_CREATED" : "DEPARTMENT_UPDATED",
                "DEPARTMENTS", "department:" + saved.getId(), "SUCCESS", saved.getCode() + " - " + saved.getName());
        return saved;
    }

    @Transactional
    public void deleteDepartment(String actor, Integer departmentId) {
        Department d = deptRepo.findById(departmentId)
                .orElseThrow(() -> new IllegalArgumentException("Department not found."));
        if (profileRepo.countByDepartmentIdOrDepartmentIgnoreCase(departmentId, d.getName()) > 0) {
            throw new IllegalArgumentException("Cannot delete department '" + d.getName()
                    + "' while employees or profiles reference it.");
        }
        deptRepo.deleteById(departmentId);
        governance.audit(actor, "DEPARTMENT_DELETED", "DEPARTMENTS", "department:" + departmentId, "SUCCESS", d.getName());
    }

    public List<Map<String, Object>> listOrgChart() {
        List<Employee> active = empRepo.findByDeletedAtIsNullOrderByIdAsc();
        Map<Integer, HrProfile> profiles = profileRepo.findAll().stream()
                .collect(Collectors.toMap(HrProfile::getEmployeeId, p -> p));
        Map<Integer, Department> depts = deptRepo.findAll().stream()
                .collect(Collectors.toMap(Department::getId, d -> d));
        return active.stream().map(e -> {
            HrProfile p = profiles.get(e.getId());
            String deptName = p == null ? "" : (p.getDepartmentId() != null && depts.containsKey(p.getDepartmentId())
                    ? depts.get(p.getDepartmentId()).getName() : p.getDepartment());
            Map<String, Object> node = new java.util.LinkedHashMap<>();
            node.put("id", e.getId());
            node.put("employeeCode", e.getEmployeeCode() != null ? e.getEmployeeCode() : String.format("EMP-%04d", e.getId()));
            node.put("fullName", e.fullName());
            node.put("jobTitle", p == null ? "" : p.getJobTitle());
            node.put("departmentName", deptName);
            node.put("managerId", p == null ? null : p.getManagerId());
            node.put("employmentStatus", p == null ? "ACTIVE" : p.getEmploymentStatus());
            return node;
        }).toList();
    }

    public List<OnboardingTask> listOnboarding(Integer employeeId) {
        return onboardingRepo.findByEmployeeIdOrderByCompletedAscIdAsc(employeeId);
    }

    @Transactional
    public OnboardingTask addOnboardingTask(String actor, Integer employeeId, OnboardingTaskRequest req) {
        if (!empRepo.existsById(employeeId)) {
            throw new IllegalArgumentException("Employee not found.");
        }
        OnboardingTask t = new OnboardingTask();
        t.setEmployeeId(employeeId);
        t.setTitle(req.title().trim());
        t.setCategory(req.category().trim().toUpperCase(Locale.ROOT));
        t.setDueDate(req.dueDate());
        OnboardingTask saved = onboardingRepo.save(t);
        governance.audit(actor, "ONBOARDING_TASK_ADDED", "EMPLOYEES", "employee:" + employeeId,
                "SUCCESS", saved.getTitle());
        return saved;
    }

    @Transactional
    public OnboardingTask toggleOnboardingTask(String actor, String role, Integer actorEmpId, Long taskId) {
        OnboardingTask t = onboardingRepo.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Onboarding task not found."));
        boolean privileged = "ADMIN".equals(role) || "HR".equals(role);
        if (!privileged && (actorEmpId == null || !actorEmpId.equals(t.getEmployeeId()))) {
            throw new SecurityException("Not authorized to update this checklist task.");
        }
        boolean next = !t.isCompleted();
        t.setCompleted(next);
        t.setCompletedBy(next ? actor : null);
        t.setCompletedAt(next ? Instant.now() : null);
        OnboardingTask saved = onboardingRepo.save(t);
        governance.audit(actor, "ONBOARDING_TASK_TOGGLED", "EMPLOYEES", "task:" + taskId,
                "SUCCESS", "completed=" + next);
        return saved;
    }

    @Transactional
    public void deleteOnboardingTask(String actor, Long taskId) {
        onboardingRepo.deleteById(taskId);
        governance.audit(actor, "ONBOARDING_TASK_DELETED", "EMPLOYEES", "task:" + taskId, "SUCCESS", "");
    }

    private void seedDefaultOnboarding(Integer employeeId) {
        List<String[]> defaults = List.of(
                new String[]{"Submit National ID & Contract copy", "HR"},
                new String[]{"Provide Bank Account & TIN number", "PAYROLL"},
                new String[]{"Complete HR Policy & Security briefing", "COMPLIANCE"},
                new String[]{"Verify workspace & system login credentials", "IT"}
        );
        LocalDate due = LocalDate.now().plusDays(14);
        for (String[] pair : defaults) {
            OnboardingTask t = new OnboardingTask();
            t.setEmployeeId(employeeId);
            t.setTitle(pair[0]);
            t.setCategory(pair[1]);
            t.setDueDate(due);
            onboardingRepo.save(t);
        }
    }

    private void recordSalaryHistory(Integer empId, BigDecimal prev, BigDecimal next,
                                     LocalDate effectiveDate, String reason, String actor) {
        SalaryHistory sh = new SalaryHistory();
        sh.setEmployeeId(empId);
        sh.setPreviousSalary(prev);
        sh.setNewSalary(next);
        sh.setEffectiveDate(effectiveDate);
        sh.setReason(reason);
        sh.setApprovedBy(actor);
        salaryHistoryRepo.save(sh);
    }

    private static int resolveAge(LocalDate dob, Integer fallbackAge) {
        if (dob != null) {
            int computed = Period.between(dob, LocalDate.now()).getYears();
            if (computed < 16 || computed > 120) {
                throw new IllegalArgumentException("Date of birth must correspond to age between 16 and 120.");
            }
            return computed;
        }
        if (fallbackAge == null || fallbackAge < 16 || fallbackAge > 120) {
            throw new IllegalArgumentException("Age must be between 16 and 120.");
        }
        return fallbackAge;
    }

    private static EmployeeView toView(Employee e, HrProfile p, Map<Integer, Department> depts, Map<Integer, String> names) {
        String deptName = "";
        if (p != null) {
            if (p.getDepartmentId() != null && depts.containsKey(p.getDepartmentId())) {
                deptName = depts.get(p.getDepartmentId()).getName();
            } else {
                deptName = p.getDepartment();
            }
        }
        Integer mgrId = p == null ? null : p.getManagerId();
        return new EmployeeView(
                e.getId(),
                e.getEmployeeCode() != null ? e.getEmployeeCode() : String.format("EMP-%04d", e.getId()),
                e.getFirstName(), e.getLastName(), e.fullName(),
                e.getCity(), e.getAddress(), e.getPhone(), e.getSalary(), e.getDateOfBirth(),
                e.getAge(), e.getSex(), e.getContractType(), e.getEmergencyContactName(),
                e.getEmergencyContactPhone(), e.getPhotoPath(), e.getDeletedAt() != null,
                p == null ? "" : p.getJobTitle(),
                p == null ? null : p.getDepartmentId(),
                deptName,
                p == null ? null : p.getHireDate(),
                p == null ? null : p.getProbationEndDate(),
                p == null ? "ACTIVE" : p.getEmploymentStatus(),
                p == null ? "" : p.getEmail(),
                mgrId,
                mgrId == null ? "" : names.getOrDefault(mgrId, ""),
                p == null ? "" : p.getBankAccount(),
                p == null ? "" : p.getTinNumber());
    }
}
