package com.eims.service;

import com.eims.dao.DepartmentDao;
import com.eims.dao.EmployeeDao;
import com.eims.model.CoreModels.DepartmentChoice;
import com.eims.model.CoreModels.EmployeeChoice;
import com.eims.model.CoreModels.EmployeeInput;
import com.eims.model.CoreModels.ProfileInput;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Business service for employees, HR profiles, departments, offboarding, and salary revisions.
 */
public final class EmployeeDirectoryService {
    private final EmployeeDao employeeDao = new EmployeeDao();
    private final DepartmentDao departmentDao = new DepartmentDao();

    public TableData employees(Session session, boolean includeTerminated) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return employeeDao.listEmployees(session, includeTerminated);
    }

    public TableData myProfile(Session session) throws SQLException {
        int empId = ValidationUtils.requireLinkedEmployee(session);
        return employeeDao.myProfile(session, empId);
    }

    public TableData employeeProfileById(Session session, int employeeId) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return employeeDao.myProfile(session, employeeId);
    }

    public TableData employeeAccountSummary(Session session, int employeeId) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return employeeDao.employeeAccountSummary(session, employeeId);
    }

    public List<EmployeeChoice> employeeChoices(Session session, boolean onlyManagers) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR, Role.MANAGER);
        return employeeDao.listChoices(session, onlyManagers);
    }

    public int saveEmployee(Session session, EmployeeInput input) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        ValidationUtils.validateEmployee(input);
        int resolvedAge = ValidationUtils.resolveAge(input.dateOfBirth(), input.age());
        EmployeeInput normalized = new EmployeeInput(
                input.id(), input.employeeCode(), input.firstName().trim(), input.lastName().trim(),
                input.city().trim(), input.address() == null ? "" : input.address().trim(),
                input.phone().trim(), input.salary(), input.dateOfBirth(), resolvedAge,
                input.sex().trim().toUpperCase(java.util.Locale.ROOT),
                input.contractType().trim().toUpperCase(java.util.Locale.ROOT),
                input.emergencyContactName() == null ? "" : input.emergencyContactName().trim(),
                input.emergencyContactPhone() == null ? "" : input.emergencyContactPhone().trim(),
                input.photoPath() == null ? "" : input.photoPath().trim());
        return employeeDao.saveEmployee(session, normalized);
    }

    public void saveProfile(Session session, ProfileInput input) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        ValidationUtils.validateProfile(input);
        employeeDao.saveProfile(session, input);
    }

    public void reviseSalary(Session session, int employeeId, BigDecimal newSalary,
                             LocalDate effectiveDate, String reason) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        ValidationUtils.validateSalary(newSalary);
        if (effectiveDate == null || reason == null || reason.isBlank() || reason.length() > 255) {
            throw new IllegalArgumentException("Effective date and reason (max 255 chars) are required.");
        }
        employeeDao.reviseSalary(session, employeeId, newSalary, effectiveDate, reason.trim());
    }

    public TableData salaryHistory(Session session, Integer employeeId) throws SQLException {
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            return employeeDao.listSalaryHistory(session, employeeId);
        }
        return employeeDao.listSalaryHistory(session, ValidationUtils.requireLinkedEmployee(session));
    }

    public void offboardEmployee(Session session, int employeeId, LocalDate terminationDate, String reason) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        if (terminationDate == null || reason == null || reason.isBlank() || reason.length() > 255) {
            throw new IllegalArgumentException("Termination date and reason are required.");
        }
        employeeDao.offboardEmployee(session, employeeId, terminationDate, reason.trim());
    }

    public void deleteEmployee(Session session, int employeeId) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        employeeDao.deleteEmployee(session, employeeId);
    }

    public TableData departments(Session session) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return departmentDao.listDepartments(session);
    }

    public List<DepartmentChoice> departmentChoices(Session session) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        return departmentDao.listChoices(session);
    }

    public void saveDepartment(Session session, Integer id, String code, String name, String description,
                               String location, BigDecimal budget, Integer headEmployeeId, boolean active) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        String cleanCode = code == null ? "" : code.trim().toUpperCase(java.util.Locale.ROOT);
        String cleanName = name == null ? "" : name.trim();
        ValidationUtils.validateDepartment(cleanCode, cleanName, budget);
        departmentDao.saveDepartment(session, id, cleanCode, cleanName,
                description == null ? "" : description.trim(),
                location == null ? "" : location.trim(), budget, headEmployeeId, active);
    }

    public void deleteDepartment(Session session, int departmentId) {
        ValidationUtils.requireRole(session, Role.ADMIN, Role.HR);
        departmentDao.deleteDepartment(session, departmentId);
    }
}
