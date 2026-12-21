package com.eims.service;

import com.eims.dao.AccountDao;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.security.PasswordHasher;
import java.security.GeneralSecurityException;
import java.sql.SQLException;

/**
 * Authentication, password change, self-registration requests, and account provisioning service.
 */
public final class AuthService {
    private final AccountDao accountDao = new AccountDao();

    public Session authenticate(String username, char[] password) throws SQLException, GeneralSecurityException {
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            throw new IllegalArgumentException("Username and password are required.");
        }
        return accountDao.authenticate(username.trim(), password);
    }

    public void registerEmployeeAccount(String username, String employeeCode, String fullName,
                                        String email, String phone, Role requestedRole,
                                        char[] password, char[] confirmation)
            throws SQLException, GeneralSecurityException {
        ValidationUtils.validateRegistration(username, fullName, email, phone, password, confirmation);
        if (requestedRole == null || requestedRole == Role.ADMIN) {
            throw new IllegalArgumentException("Self-registration is available for STAFF, MANAGER, or HR roles.");
        }
        String cleanCode = employeeCode == null ? "" : employeeCode.trim().toUpperCase(java.util.Locale.ROOT);
        if (cleanCode.length() > 24) {
            throw new IllegalArgumentException("Employee code cannot exceed 24 characters.");
        }
        String hash = PasswordHasher.hash(password);
        accountDao.submitRegistrationRequest(
                username.trim(), hash, cleanCode, fullName.trim(),
                email.trim(), phone.trim(), requestedRole);
    }

    public TableData registrationRequests(Session session, String statusFilter) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN);
        return accountDao.listRegistrationRequests(session, statusFilter);
    }

    public void approveRegistrationRequest(Session session, long requestId, Integer employeeId,
                                           Role assignedRole, String note) {
        ValidationUtils.requireRole(session, Role.ADMIN);
        if (assignedRole == null || (assignedRole != Role.ADMIN && employeeId == null)) {
            throw new IllegalArgumentException("Select a valid role and link an employee record.");
        }
        if (note != null && note.length() > 255) {
            throw new IllegalArgumentException("Decision note cannot exceed 255 characters.");
        }
        accountDao.approveRegistrationRequest(session, requestId, employeeId, assignedRole,
                note == null ? "" : note.trim());
    }

    public void rejectRegistrationRequest(Session session, long requestId, String note) {
        ValidationUtils.requireRole(session, Role.ADMIN);
        if (note != null && note.length() > 255) {
            throw new IllegalArgumentException("Decision note cannot exceed 255 characters.");
        }
        accountDao.rejectRegistrationRequest(session, requestId, note == null ? "" : note.trim());
    }

    public TableData accounts(Session session) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN);
        return accountDao.listAccounts(session);
    }

    public TableData legacyAccounts(Session session) throws SQLException {
        ValidationUtils.requireRole(session, Role.ADMIN);
        return accountDao.listLegacyUnlinkedAccounts(session);
    }

    public void changePassword(Session session, char[] current, char[] replacement) {
        accountDao.changePassword(session, current, replacement);
    }

    public void setAccount(Session session, String username, Role role, Integer linkedEmployee,
                           char[] temporaryPassword, boolean active) throws GeneralSecurityException {
        ValidationUtils.requireRole(session, Role.ADMIN);
        if (username == null || username.isBlank() || username.length() > 23
                || (role != Role.ADMIN && linkedEmployee == null)) {
            throw new IllegalArgumentException("Enter a valid username, role, and employee link.");
        }
        if (username.equalsIgnoreCase(session.username())) {
            throw new IllegalArgumentException("You cannot modify your own account here.");
        }
        if (temporaryPassword == null || temporaryPassword.length < 8 || temporaryPassword.length > 255) {
            throw new IllegalArgumentException("Temporary password must contain 8 to 255 characters.");
        }
        String hash = PasswordHasher.hash(temporaryPassword);
        accountDao.upsertAccount(session, username.trim(), role, linkedEmployee, hash, active);
    }
}
