package com.eims;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.eims.model.CoreModels.EmployeeInput;
import com.eims.model.CoreModels.ProfileInput;
import com.eims.model.CoreModels.Session;
import com.eims.model.Enums.Role;
import com.eims.service.AuthService;
import com.eims.service.EmployeeDirectoryService;
import com.eims.service.LeaveAndAttendanceService;
import com.eims.service.PayrollAndTalentService;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class HrServiceMySqlTest {
    @Test
    void refusesToLinkDuplicateLegacyLoginsWithoutDeletingThem() throws Exception {
        assumeTrue("YES".equals(System.getenv("EIS_HR_TEST_CONFIRM_DISPOSABLE"))
                && "YES".equals(System.getenv("EIS_HR_TEST_LEGACY")),
                "Requires a disposable legacy database containing duplicate temesgen logins");
        AuthService auth = new AuthService();
        Session admin = auth.authenticate("lami", "chemeda".toCharArray());
        assertThrows(IllegalArgumentException.class,
                () -> auth.setAccount(admin, "temesgen", Role.ADMIN, null, "temporary-password".toCharArray(), true));
        var matches = auth.legacyAccounts(admin).rows().stream()
                .filter(row -> "temesgen".equals(row[0])).toList();
        assertEquals(1, matches.size());
        assertEquals(2L, ((Number) matches.get(0)[1]).longValue());
    }

    @Test
    void managesAccountsDepartmentsLeaveAttendanceAndPayrollWorkflows() throws Exception {
        assumeTrue("YES".equals(System.getenv("EIS_HR_TEST_CONFIRM_DISPOSABLE")),
                "Requires a disposable MySQL server initialized with all database scripts");
        AuthService auth = new AuthService();
        EmployeeDirectoryService directory = new EmployeeDirectoryService();
        LeaveAndAttendanceService leaveAtt = new LeaveAndAttendanceService();
        PayrollAndTalentService payrollTalent = new PayrollAndTalentService();

        Session admin = auth.authenticate("lami", "chemeda".toCharArray());
        assertThrows(IllegalArgumentException.class,
                () -> auth.setAccount(admin, "l\u00e1mi", Role.ADMIN, null, "temporary-password".toCharArray(), false));

        int managerId = directory.saveEmployee(admin, new EmployeeInput(
                null, null, "Manager", "Test", "City", "", "123456789",
                new BigDecimal("1000.00"), null, 30, "M", "FULL_TIME", "", ""));
        int staffId = directory.saveEmployee(admin, new EmployeeInput(
                null, null, "Staff", "Test", "City", "", "123456780",
                new BigDecimal("900.00"), null, 30, "F", "FULL_TIME", "", ""));
        int hrId = directory.saveEmployee(admin, new EmployeeInput(
                null, null, "Human", "Resources", "City", "", "123456781",
                new BigDecimal("1100.00"), null, 30, "F", "FULL_TIME", "", ""));
        directory.saveEmployee(admin, new EmployeeInput(
                staffId, null, "Staff", "Updated", "City", "", "123456780",
                new BigDecimal("950.00"), null, 30, "F", "FULL_TIME", "", ""));
        int removableId = directory.saveEmployee(admin, new EmployeeInput(
                null, null, "Temporary", "Test", "City", "", "123456782",
                new BigDecimal("1000.00"), null, 30, "M", "CONTRACT", "", ""));
        directory.deleteEmployee(admin, removableId);
        assertEquals(3, directory.employees(admin, false).rows().size());

        char[] temporary = "temporary-password".toCharArray();
        auth.setAccount(admin, "manager-test", Role.MANAGER, managerId, temporary, true);
        auth.setAccount(admin, "staff-test", Role.STAFF, staffId, temporary, true);
        auth.setAccount(admin, "hr-test", Role.HR, hrId, temporary, true);
        assertThrows(RuntimeException.class,
                () -> auth.setAccount(admin, "collision", Role.STAFF, staffId, temporary, true));

        Session staffSession = auth.authenticate("staff-test", temporary);
        assertTrue(staffSession.mustChangePassword());
        assertThrows(IllegalArgumentException.class, () -> directory.myProfile(staffSession));
        auth.changePassword(staffSession, temporary, "new-password".toCharArray());
        assertFalse(auth.authenticate("staff-test", "new-password".toCharArray()).mustChangePassword());

        Session manager = auth.authenticate("manager-test", temporary);
        auth.changePassword(manager, temporary, "manager-password".toCharArray());
        Session hr = auth.authenticate("hr-test", temporary);
        auth.changePassword(hr, temporary, "hr-password".toCharArray());

        directory.saveProfile(admin, new ProfileInput(
                staffId, "Engineer", null, "Engineering", LocalDate.of(2025, 1, 1),
                null, "ACTIVE", "staff@example.com", managerId));
        leaveAtt.requestLeave(staffSession, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 5), "ANNUAL", "Holiday");
        int requestId = ((Number) leaveAtt.leaveRequests(staffSession, "ALL").rows().get(0)[0]).intValue();
        leaveAtt.decideLeave(manager, requestId, true, "Approved by manager");
        leaveAtt.decideLeave(hr, requestId, true, "Approved by HR");
        assertEquals("APPROVED", leaveAtt.leaveRequests(staffSession, "ALL").rows().get(0)[7]);

        leaveAtt.checkIn(staffSession);
        leaveAtt.checkOut(staffSession);
        var attRow = leaveAtt.attendance(staffSession, LocalDate.now().minusDays(1), LocalDate.now()).rows().get(0);
        int attendanceId = ((Number) attRow[0]).intValue();
        LocalDateTime checkIn = LocalDateTime.parse(attRow[4].toString().replace(' ', 'T'));
        leaveAtt.correctAttendance(hr, attendanceId, checkIn, checkIn.plusMinutes(5), "Adjusted");

        payrollTalent.generatePayrollRun(hr, 2027, 1);
        payrollTalent.finalizePayrollRun(hr, 2027, 1);
        assertTrue(payrollTalent.auditEvents(admin, "ALL", 0, 50).rows().size() >= 10);
    }
}
