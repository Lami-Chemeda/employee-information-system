package com.eims.api.controller;

import com.eims.api.dto.Dtos.*;
import com.eims.api.entity.Department;
import com.eims.api.entity.OnboardingTask;
import com.eims.api.entity.SalaryHistory;
import com.eims.api.security.UserPrincipal;
import com.eims.api.service.DashboardService;
import com.eims.api.service.EmployeeAndDeptService;
import com.eims.api.service.FaceBiometricService;
import com.eims.api.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api")
@Tag(name = "Organization, Dashboard & Employees", description = "Role-scoped dashboard KPIs, employee lifecycle, profiles, salary history, and departments")
public class OrgController {

    private final DashboardService dashboardService;
    private final EmployeeAndDeptService orgService;
    private final FaceBiometricService faceBiometricService;
    private final AuthService authService;

    public OrgController(DashboardService dashboardService, EmployeeAndDeptService orgService,
                         FaceBiometricService faceBiometricService, AuthService authService) {
        this.dashboardService = dashboardService;
        this.orgService = orgService;
        this.faceBiometricService = faceBiometricService;
        this.authService = authService;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@AuthenticationPrincipal UserPrincipal principal,
                                       @RequestParam(required = false) String department) {
        return dashboardService.load(principal.username(), principal.role(), principal.employeeId(), department);
    }

    @GetMapping("/employees")
    public List<EmployeeView> listEmployees(@AuthenticationPrincipal UserPrincipal principal,
                                            @RequestParam(defaultValue = "false") boolean includeTerminated) {
        boolean isHrOrAdmin = "ADMIN".equals(principal.role()) || "HR".equals(principal.role());
        List<EmployeeView> all = orgService.listEmployees(isHrOrAdmin && includeTerminated);
        if (isHrOrAdmin || "MANAGER".equals(principal.role())) {
            return all;
        }
        return all.stream()
                .filter(e -> principal.employeeId() != null && e.id().equals(principal.employeeId()))
                .toList();
    }

    @GetMapping("/employees/{id}")
    public EmployeeView getEmployee(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Integer id) {
        boolean isPrivileged = !"STAFF".equals(principal.role());
        if (!isPrivileged && !id.equals(principal.employeeId())) {
            throw new SecurityException("Staff can only view their own employee record.");
        }
        return orgService.getEmployee(id);
    }

    @PostMapping("/employees")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    @Transactional
    public EmployeeView createEmployee(@AuthenticationPrincipal UserPrincipal principal,
                                       @Valid @RequestBody EmployeeRequest req) {
        if (!req.faceConsentGiven() || req.faceDescriptor() == null) {
            throw new IllegalArgumentException("Employee consent and a live face capture are required to enroll face verification.");
        }
        if ("ADMIN".equals(principal.role()) && (req.email() == null || req.email().isBlank()
                || req.loginUsername() == null || req.loginUsername().isBlank()
                || req.temporaryPassword() == null || req.temporaryPassword().isBlank())) {
            throw new IllegalArgumentException("Enter the employee work email, login username, and temporary password.");
        }
        EmployeeView created = orgService.saveEmployee(principal.username(), null, req);
        faceBiometricService.enroll(created.id(), req.faceDescriptor(), principal.username());
        if ("ADMIN".equals(principal.role())) {
            authService.createEmployeeLogin(principal.username(), req.loginUsername(), created.id(), req.temporaryPassword());
        }
        return created;
    }

    @PutMapping("/employees/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    @Transactional
    public EmployeeView updateEmployee(@AuthenticationPrincipal UserPrincipal principal,
                                       @PathVariable Integer id,
                                       @Valid @RequestBody EmployeeRequest req) {
        EmployeeView updated = orgService.saveEmployee(principal.username(), id, req);
        if (req.faceDescriptor() != null) {
            if (!req.faceConsentGiven()) throw new IllegalArgumentException("Employee consent is required to update face enrollment.");
            faceBiometricService.enroll(updated.id(), req.faceDescriptor(), principal.username());
        }
        return updated;
    }

    @PutMapping("/employees/{id}/profile")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public EmployeeView saveProfile(@AuthenticationPrincipal UserPrincipal principal,
                                    @PathVariable Integer id,
                                    @Valid @RequestBody ProfileRequest req) {
        return orgService.saveProfile(principal.username(), id, req);
    }

    @PostMapping("/employees/{id}/salary-revisions")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, String> reviseSalary(@AuthenticationPrincipal UserPrincipal principal,
                                            @PathVariable Integer id,
                                            @Valid @RequestBody SalaryRevisionRequest req) {
        orgService.reviseSalary(principal.username(), id, req);
        return Map.of("message", "Salary updated and revision logged.");
    }

    @GetMapping("/employees/{id}/salary-history")
    public List<SalaryHistory> salaryHistory(@AuthenticationPrincipal UserPrincipal principal,
                                             @PathVariable Integer id) {
        if ("STAFF".equals(principal.role()) && !id.equals(principal.employeeId())) {
            throw new SecurityException("Staff can only view their own salary history.");
        }
        return orgService.listSalaryHistory(id);
    }

    @PostMapping("/employees/{id}/offboard")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    @Transactional
    public Map<String, String> offboard(@AuthenticationPrincipal UserPrincipal principal,
                                        @PathVariable Integer id,
                                        @Valid @RequestBody OffboardRequest req) {
        orgService.offboardEmployee(principal.username(), principal.employeeId(), id, req);
        faceBiometricService.delete(id);
        return Map.of("message", "Employee offboarded.");
    }

    @DeleteMapping("/employees/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, String> deleteEmployee(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable Integer id) {
        orgService.deleteEmployee(principal.username(), id);
        return Map.of("message", "Employee permanently deleted.");
    }

    @GetMapping("/org-chart")
    public List<Map<String, Object>> orgChart() {
        return orgService.listOrgChart();
    }

    @GetMapping("/employees/{id}/onboarding")
    public List<OnboardingTask> listOnboarding(@AuthenticationPrincipal UserPrincipal principal,
                                               @PathVariable Integer id) {
        if ("STAFF".equals(principal.role()) && !id.equals(principal.employeeId())) {
            throw new SecurityException("Staff can only view their own onboarding checklist.");
        }
        return orgService.listOnboarding(id);
    }

    @PostMapping("/employees/{id}/onboarding")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public OnboardingTask addOnboarding(@AuthenticationPrincipal UserPrincipal principal,
                                        @PathVariable Integer id,
                                        @Valid @RequestBody OnboardingTaskRequest req) {
        return orgService.addOnboardingTask(principal.username(), id, req);
    }

    @PatchMapping("/onboarding/{taskId}/toggle")
    public OnboardingTask toggleOnboarding(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable Long taskId) {
        return orgService.toggleOnboardingTask(principal.username(), principal.role(), principal.employeeId(), taskId);
    }

    @DeleteMapping("/onboarding/{taskId}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, String> deleteOnboarding(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable Long taskId) {
        orgService.deleteOnboardingTask(principal.username(), taskId);
        return Map.of("message", "Onboarding task deleted.");
    }

    @GetMapping("/departments")
    public List<DepartmentView> listDepartments() {
        return orgService.listDepartments();
    }

    @PostMapping("/departments")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Department createDepartment(@AuthenticationPrincipal UserPrincipal principal,
                                     @Valid @RequestBody DepartmentRequest req) {
        return orgService.saveDepartment(principal.username(), null, req);
    }

    @PutMapping("/departments/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Department updateDepartment(@AuthenticationPrincipal UserPrincipal principal,
                                     @PathVariable Integer id,
                                     @Valid @RequestBody DepartmentRequest req) {
        return orgService.saveDepartment(principal.username(), id, req);
    }

    @DeleteMapping("/departments/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Map<String, String> deleteDepartment(@AuthenticationPrincipal UserPrincipal principal,
                                                @PathVariable Integer id) {
        orgService.deleteDepartment(principal.username(), id);
        return Map.of("message", "Department deleted.");
    }
}
