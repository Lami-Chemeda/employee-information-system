package com.eims.ui;

import com.eims.model.CoreModels.DepartmentChoice;
import com.eims.model.CoreModels.EmployeeChoice;
import com.eims.model.CoreModels.EmployeeInput;
import com.eims.model.CoreModels.ProfileInput;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.ContractType;
import com.eims.model.Enums.DocumentType;
import com.eims.model.Enums.EmploymentStatus;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.DocumentInput;
import com.eims.model.HrModels.LeavePolicy;
import com.eims.model.HrModels.PayslipDetail;
import com.eims.model.HrModels.ReviewInput;
import com.eims.service.AuthService;
import com.eims.service.EmployeeDirectoryService;
import com.eims.service.LeaveAndAttendanceService;
import com.eims.service.PayrollAndTalentService;
import com.eims.service.ReportExportService;
import com.eims.service.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;

/**
 * Styled modal dialogs, tabbed employee profile viewer, and printable report viewers.
 */
public final class HrDialogs {
    private HrDialogs() {
    }

    private static boolean showForm(JFrame owner, String title, String subtitle,
                                    String[] labels, JComponent[] fields, String confirmLabel) {
        final boolean[] confirmed = {false};
        JDialog dialog = new JDialog(owner, title, true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel header = new JPanel();
        header.setBackground(UiTheme.SIDEBAR_BG);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
        JLabel titleLbl = new JLabel(title);
        titleLbl.setForeground(Color.WHITE);
        titleLbl.setFont(new Font("SansSerif", Font.BOLD, 16));
        JLabel subLbl = new JLabel(subtitle);
        subLbl.setForeground(new Color(203, 213, 225));
        subLbl.setFont(UiTheme.FONT_SMALL);
        header.add(titleLbl);
        header.add(subLbl);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        for (int i = 0; i < labels.length; i++) {
            gbc.gridy = i;
            gbc.gridx = 0;
            gbc.weightx = 0.0;
            JLabel lbl = new JLabel(labels[i]);
            lbl.setFont(UiTheme.FONT_BOLD);
            lbl.setForeground(UiTheme.TEXT_PRIMARY);
            form.add(lbl, gbc);

            gbc.gridx = 1;
            gbc.weightx = 1.0;
            if (fields[i] instanceof JTextField tf) {
                UiTheme.styleField(tf);
                tf.setPreferredSize(new Dimension(270, 34));
            } else if (fields[i] instanceof JComboBox<?>) {
                fields[i].setPreferredSize(new Dimension(270, 34));
            }
            form.add(fields[i], gbc);
        }

        JScrollPane scroll = new JScrollPane(form);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        int prefHeight = Math.min(500, Math.max(180, labels.length * 42 + 28));
        scroll.setPreferredSize(new Dimension(580, prefHeight));

        JButton cancelBtn = UiTheme.secondaryButton("Cancel");
        cancelBtn.addActionListener(e -> dialog.dispose());
        JButton saveBtn = UiTheme.primaryButton(confirmLabel);
        saveBtn.addActionListener(e -> {
            confirmed[0] = true;
            dialog.dispose();
        });

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        footer.setBackground(UiTheme.BG_SURFACE);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.BORDER_COLOR));
        footer.add(cancelBtn);
        footer.add(saveBtn);

        JPanel root = new JPanel(new BorderLayout());
        root.add(header, BorderLayout.NORTH);
        root.add(scroll, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(saveBtn);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
        return confirmed[0];
    }

    private static JTextField text(String value) {
        return new JTextField(value == null ? "" : value, 22);
    }

    private static JPanel filePickerPanel(JFrame owner, JTextField pathField) {
        UiTheme.styleField(pathField);
        JButton browseBtn = UiTheme.secondaryButton("Browse...");
        browseBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) {
                pathField.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        panel.setBackground(Color.WHITE);
        panel.add(pathField, BorderLayout.CENTER);
        panel.add(browseBtn, BorderLayout.EAST);
        return panel;
    }

    private static BigDecimal parseMoney(String raw, String field) {
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Enter a valid numeric amount for " + field + " (e.g. 2500.00).");
        }
    }

    private static int parseInt(String raw, String field) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Enter a valid whole number for " + field + ".");
        }
    }

    public static void employeeForm(JFrame owner, Session session, EmployeeDirectoryService service,
                                    JTable table, boolean edit) throws Exception {
        Integer id = edit ? UiTheme.selectedIntId(table) : null;
        JTextField code = text(edit ? UiTheme.selectedString(table, 1) : "");
        JTextField first = text(edit ? UiTheme.selectedString(table, 2) : "");
        JTextField last = text(edit ? UiTheme.selectedString(table, 3) : "");
        JTextField city = text(edit ? UiTheme.selectedString(table, 4) : "");
        JTextField address = text(edit ? UiTheme.selectedString(table, 5) : "");
        JTextField phone = text(edit ? UiTheme.selectedString(table, 6) : "");
        JTextField salary = text(edit ? UiTheme.selectedString(table, 7) : "0.00");
        JTextField dob = text(edit ? UiTheme.selectedString(table, 8) : "");
        JTextField age = text(edit ? UiTheme.selectedString(table, 9) : "25");
        JComboBox<String> sex = new JComboBox<>(new String[]{"M", "F"});
        if (edit && !UiTheme.selectedString(table, 10).isBlank()) {
            sex.setSelectedItem(UiTheme.selectedString(table, 10).trim().toUpperCase(Locale.ROOT));
        }
        JComboBox<ContractType> contract = new JComboBox<>(ContractType.values());
        if (edit && !UiTheme.selectedString(table, 11).isBlank()) {
            contract.setSelectedItem(ContractType.parse(UiTheme.selectedString(table, 11)));
        }
        JTextField emergName = text(edit ? UiTheme.selectedString(table, 20) : "");
        JTextField emergPhone = text(edit ? UiTheme.selectedString(table, 21) : "");
        JTextField photoPath = text(edit ? UiTheme.selectedString(table, 22) : "");

        if (!showForm(owner,
                edit ? "Edit Employee #" + id : "Add New Employee",
                "Dates accept YYYY-MM-DD (1994-02-01) or DD/MM/YYYY (01/02/1994). Age auto-calculates when DOB is provided.",
                new String[]{
                        "Employee Code (auto if blank)", "First Name *", "Last Name *",
                        "City *", "Address", "Phone *", "Monthly Salary *",
                        "Date of Birth (optional)", "Age (if DOB blank)",
                        "Sex *", "Contract Type *", "Emergency Contact Name",
                        "Emergency Contact Phone", "Photo File (optional)"
                },
                new JComponent[]{
                        code, first, last, city, address, phone, salary,
                        dob, age, sex, contract, emergName, emergPhone, filePickerPanel(owner, photoPath)
                },
                edit ? "Save Changes" : "Create Employee")) {
            return;
        }
        LocalDate parsedDob = ValidationUtils.parseFlexibleDate(dob.getText(), "Date of Birth");
        int parsedAge = parsedDob != null ? 25 : (age.getText().isBlank() ? 25 : parseInt(age.getText(), "Age"));
        service.saveEmployee(session, new EmployeeInput(
                id, code.getText().trim(), first.getText().trim(), last.getText().trim(),
                city.getText().trim(), address.getText().trim(), phone.getText().trim(),
                parseMoney(salary.getText(), "Monthly Salary"), parsedDob, parsedAge,
                (String) sex.getSelectedItem(), ((ContractType) contract.getSelectedItem()).name(),
                emergName.getText().trim(), emergPhone.getText().trim(), photoPath.getText().trim()));
    }

    public static void showEmployeeFullProfileDialog(JFrame owner, Session session,
                                                     EmployeeDirectoryService dirService,
                                                     LeaveAndAttendanceService leaveAttService,
                                                     PayrollAndTalentService payrollTalentService,
                                                     JTable employeesTable) throws Exception {
        int empId = UiTheme.selectedIntId(employeesTable);
        TableData profileData = dirService.employeeProfileById(session, empId);
        if (profileData.rows().isEmpty()) {
            throw new IllegalArgumentException("Employee record not found.");
        }
        Object[] r = profileData.rows().get(0);
        String fullName = str(r[2]) + " " + str(r[3]) + " (" + str(r[1]) + ")";

        JDialog dialog = new JDialog(owner, "Employee Full Profile — " + fullName, true);
        dialog.setLayout(new BorderLayout());

        JPanel header = new JPanel();
        header.setBackground(UiTheme.SIDEBAR_BG);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
        JLabel title = new JLabel(fullName);
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        JLabel sub = new JLabel((str(r[11]).isEmpty() ? "Staff" : str(r[11]))
                + (str(r[12]).isEmpty() ? "" : " · " + str(r[12]))
                + " · Status: " + (str(r[15]).isEmpty() ? "ACTIVE" : str(r[15])));
        sub.setForeground(new Color(203, 213, 225));
        header.add(title);
        header.add(sub);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(UiTheme.FONT_BOLD);

        tabs.addTab("Personal", keyValueCard(new String[][]{
                {"Employee ID", str(r[0])},
                {"Employee Code", str(r[1])},
                {"Full Name", str(r[2]) + " " + str(r[3])},
                {"City", str(r[4])},
                {"Address", str(r[5])},
                {"Phone", str(r[6])},
                {"Date of Birth", str(r[7])},
                {"Age / Sex", str(r[8]) + " / " + str(r[9])},
                {"Emergency Contact", str(r[19]) + (str(r[20]).isEmpty() ? "" : " (" + str(r[20]) + ")")}
        }));

        tabs.addTab("Employment", keyValueCard(new String[][]{
                {"Job Title", str(r[11])},
                {"Department", str(r[12])},
                {"Contract Type", str(r[10])},
                {"Hire Date", str(r[13])},
                {"Probation End", str(r[14])},
                {"Employment Status", str(r[15])},
                {"Work Email", str(r[16])},
                {"Reporting Manager", str(r[18]) + (str(r[17]).isEmpty() ? "" : " (#" + str(r[17]) + ")")}
        }));

        tabs.addTab("Salary History", tableTab(dirService.salaryHistory(session, empId)));
        tabs.addTab("Leave Balances", tableTab(leaveAttService.employeeBalances(session, empId, LocalDate.now().getYear())));
        tabs.addTab("Leave Ledger", tableTab(leaveAttService.balanceTransactions(session, empId)));
        tabs.addTab("Account", tableTab(dirService.employeeAccountSummary(session, empId)));

        TableData docs = filterByEmployeeId(payrollTalentService.documents(session), 1, empId);
        tabs.addTab("Documents", tableTab(docs));

        TableData reviews = filterByEmployeeId(payrollTalentService.reviews(session), 1, empId);
        tabs.addTab("Performance", tableTab(reviews));

        JButton closeBtn = UiTheme.primaryButton("Close");
        closeBtn.addActionListener(e -> dialog.dispose());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 10));
        footer.setBackground(UiTheme.BG_SURFACE);
        footer.add(closeBtn);

        dialog.add(header, BorderLayout.NORTH);
        dialog.add(tabs, BorderLayout.CENTER);
        dialog.add(footer, BorderLayout.SOUTH);
        dialog.setSize(new Dimension(860, 560));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static JPanel keyValueCard(String[][] pairs) {
        JPanel panel = new JPanel(new GridLayout(0, 2, 14, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        for (String[] pair : pairs) {
            JLabel k = new JLabel(pair[0]);
            k.setForeground(UiTheme.TEXT_MUTED);
            k.setFont(UiTheme.FONT_BOLD);
            JLabel v = new JLabel(pair[1] == null || pair[1].isBlank() ? "—" : pair[1]);
            v.setForeground(UiTheme.TEXT_PRIMARY);
            v.setFont(UiTheme.FONT_BODY);
            panel.add(k);
            panel.add(v);
        }
        return panel;
    }

    private static JScrollPane tableTab(TableData data) {
        JTable tbl = new JTable();
        UiTheme.styleTable(tbl);
        UiTheme.populateTable(tbl, data);
        tbl.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        return new JScrollPane(tbl);
    }

    private static TableData filterByEmployeeId(TableData source, int empCol, int empId) {
        List<Object[]> filtered = source.rows().stream()
                .filter(row -> row[empCol] != null && Integer.parseInt(row[empCol].toString()) == empId)
                .toList();
        return new TableData(source.columns(), filtered);
    }

    private static String str(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    public static void profileForm(JFrame owner, Session session, EmployeeDirectoryService service,
                                   JTable table) throws Exception {
        int id = UiTheme.selectedIntId(table);
        JTextField jobTitle = text(UiTheme.selectedString(table, 12));
        String currentDeptName = UiTheme.selectedString(table, 13);

        List<DepartmentChoice> deptList = service.departmentChoices(session);
        JComboBox<Object> deptBox = new JComboBox<>();
        deptBox.addItem("(Unassigned)");
        DepartmentChoice selectedDept = null;
        for (DepartmentChoice d : deptList) {
            deptBox.addItem(d);
            if (d.name().equalsIgnoreCase(currentDeptName)) {
                selectedDept = d;
            }
        }
        if (selectedDept != null) {
            deptBox.setSelectedItem(selectedDept);
        }

        JTextField hireDate = text(UiTheme.selectedString(table, 14));
        JTextField probationDate = text(UiTheme.selectedString(table, 15));
        JComboBox<EmploymentStatus> status = new JComboBox<>(EmploymentStatus.values());
        if (!UiTheme.selectedString(table, 16).isBlank()) {
            status.setSelectedItem(EmploymentStatus.parse(UiTheme.selectedString(table, 16)));
        }
        JTextField email = text(UiTheme.selectedString(table, 17));

        String currentManagerId = UiTheme.selectedString(table, 18);
        List<EmployeeChoice> managers = service.employeeChoices(session, true);
        JComboBox<Object> managerBox = new JComboBox<>();
        managerBox.addItem("(No manager)");
        for (EmployeeChoice m : managers) {
            if (m.id() != id) {
                managerBox.addItem(m);
                if (!currentManagerId.isBlank() && String.valueOf(m.id()).equals(currentManagerId)) {
                    managerBox.setSelectedItem(m);
                }
            }
        }

        if (!showForm(owner,
                "Edit HR Profile #" + id,
                "Assign department, reporting manager, employment status, and key dates (YYYY-MM-DD or DD/MM/YYYY).",
                new String[]{
                        "Job Title", "Department", "Hire Date",
                        "Probation End Date", "Employment Status", "Work Email", "Reporting Manager"
                },
                new JComponent[]{jobTitle, deptBox, hireDate, probationDate, status, email, managerBox},
                "Save Profile")) {
            return;
        }
        Integer deptId = deptBox.getSelectedItem() instanceof DepartmentChoice d ? d.id() : null;
        String deptName = deptBox.getSelectedItem() instanceof DepartmentChoice d ? d.name() : "";
        Integer mgrId = managerBox.getSelectedItem() instanceof EmployeeChoice m ? m.id() : null;
        service.saveProfile(session, new ProfileInput(
                id, jobTitle.getText().trim(), deptId, deptName,
                ValidationUtils.parseFlexibleDate(hireDate.getText(), "Hire Date"),
                ValidationUtils.parseFlexibleDate(probationDate.getText(), "Probation End Date"),
                ((EmploymentStatus) status.getSelectedItem()).name(),
                email.getText().trim(), mgrId));
    }

    public static void salaryRevisionForm(JFrame owner, Session session, EmployeeDirectoryService service,
                                          JTable table) {
        int id = UiTheme.selectedIntId(table);
        String name = UiTheme.selectedString(table, 2) + " " + UiTheme.selectedString(table, 3);
        JTextField newSalary = text(UiTheme.selectedString(table, 7));
        JTextField effectiveDate = text(LocalDate.now().toString());
        JTextField reason = text("");
        if (!showForm(owner,
                "Revise Salary — " + name,
                "Records an effective-dated compensation change used for payroll and salary history.",
                new String[]{"New Monthly Salary *", "Effective Date *", "Reason / Approval Note *"},
                new JComponent[]{newSalary, effectiveDate, reason},
                "Apply Revision")) {
            return;
        }
        service.reviseSalary(session, id, parseMoney(newSalary.getText(), "New Monthly Salary"),
                ValidationUtils.requireFlexibleDate(effectiveDate.getText(), "Effective Date"),
                reason.getText().trim());
    }

    public static void offboardForm(JFrame owner, Session session, EmployeeDirectoryService service, JTable table) {
        int id = UiTheme.selectedIntId(table);
        String name = UiTheme.selectedString(table, 2) + " " + UiTheme.selectedString(table, 3);
        JTextField date = text(LocalDate.now().toString());
        JTextField reason = text("");
        if (!showForm(owner,
                "Offboard Employee — " + name,
                "Marks employee TERMINATED and disables login while preserving attendance, payroll, and audit history.",
                new String[]{"Termination Date *", "Exit Reason *"},
                new JComponent[]{date, reason},
                "Confirm Offboard")) {
            return;
        }
        service.offboardEmployee(session, id,
                ValidationUtils.requireFlexibleDate(date.getText(), "Termination Date"),
                reason.getText().trim());
    }

    public static void departmentForm(JFrame owner, Session session, EmployeeDirectoryService service,
                                      JTable table, boolean edit) throws Exception {
        Integer id = edit ? UiTheme.selectedIntId(table) : null;
        JTextField code = text(edit ? UiTheme.selectedString(table, 1) : "");
        JTextField name = text(edit ? UiTheme.selectedString(table, 2) : "");
        JTextField description = text(edit ? UiTheme.selectedString(table, 3) : "");
        JTextField location = text(edit ? UiTheme.selectedString(table, 4) : "");
        JTextField budget = text(edit ? UiTheme.selectedString(table, 5) : "0.00");
        String currentHeadId = edit ? UiTheme.selectedString(table, 7) : "";

        JComboBox<Object> headBox = new JComboBox<>();
        headBox.addItem("(None)");
        for (EmployeeChoice e : service.employeeChoices(session, false)) {
            headBox.addItem(e);
            if (!currentHeadId.isBlank() && String.valueOf(e.id()).equals(currentHeadId)) {
                headBox.setSelectedItem(e);
            }
        }
        JComboBox<String> active = new JComboBox<>(new String[]{"Yes", "No"});
        if (edit && "false".equalsIgnoreCase(UiTheme.selectedString(table, 10))) {
            active.setSelectedItem("No");
        }

        if (!showForm(owner,
                edit ? "Edit Department #" + id : "Add Department",
                "Configure organizational unit code, description, location, budget, and department head.",
                new String[]{"Code (e.g. ENG) *", "Department Name *", "Description",
                        "Location", "Annual Budget *", "Department Head", "Active"},
                new JComponent[]{code, name, description, location, budget, headBox, active},
                edit ? "Save Department" : "Create Department")) {
            return;
        }
        Integer headId = headBox.getSelectedItem() instanceof EmployeeChoice e ? e.id() : null;
        service.saveDepartment(session, id, code.getText().trim(), name.getText().trim(),
                description.getText().trim(), location.getText().trim(),
                parseMoney(budget.getText(), "Annual Budget"),
                headId, "Yes".equals(active.getSelectedItem()));
    }

    public static void accountForm(JFrame owner, Session session, AuthService authService,
                                   EmployeeDirectoryService directoryService) throws Exception {
        JTextField username = text("");
        JComboBox<Role> role = new JComboBox<>(Role.values());
        JComboBox<Object> empBox = new JComboBox<>();
        empBox.addItem("(No employee link — ADMIN only)");
        for (EmployeeChoice e : directoryService.employeeChoices(session, false)) {
            empBox.addItem(e);
        }
        JComboBox<String> active = new JComboBox<>(new String[]{"Yes", "No"});
        JPasswordField temporary = new JPasswordField(22);

        if (!showForm(owner,
                "Create / Link / Reset Account",
                "Sets a temporary password that the user must rotate on next sign-in.",
                new String[]{
                        "Username *", "Role *", "Linked Employee", "Active", "Temporary Password (8+ chars) *"
                },
                new JComponent[]{username, role, empBox, active, temporary},
                "Save Account")) {
            return;
        }
        char[] password = temporary.getPassword();
        try {
            Integer empId = empBox.getSelectedItem() instanceof EmployeeChoice e ? e.id() : null;
            authService.setAccount(session, username.getText().trim(),
                    (Role) role.getSelectedItem(), empId, password, "Yes".equals(active.getSelectedItem()));
            JOptionPane.showMessageDialog(owner,
                    "Account saved. The user must change the temporary password at next sign-in.");
        } finally {
            Arrays.fill(password, '\0');
            temporary.setText("");
        }
    }

    public static void leaveRequestForm(JFrame owner, Session session, LeaveAndAttendanceService service)
            throws Exception {
        List<LeavePolicy> policies = service.activePolicies(session);
        JComboBox<LeavePolicy> typeBox = new JComboBox<>(policies.toArray(new LeavePolicy[0]));
        JTextField start = text(LocalDate.now().toString());
        JTextField end = text(LocalDate.now().toString());
        JTextField reason = text("");
        JTextField attachment = text("");
        if (!showForm(owner,
                "Request Leave",
                "Weekends and company holidays are automatically excluded. Supporting docs may be required by policy.",
                new String[]{"Leave Type *", "Start Date *", "End Date *", "Reason *", "Attachment (optional)"},
                new JComponent[]{typeBox, start, end, reason, filePickerPanel(owner, attachment)},
                "Submit Leave Request")) {
            return;
        }
        LeavePolicy policy = (LeavePolicy) typeBox.getSelectedItem();
        if (policy == null) {
            throw new IllegalArgumentException("No active leave policies configured.");
        }
        service.requestLeave(session,
                ValidationUtils.requireFlexibleDate(start.getText(), "Start Date"),
                ValidationUtils.requireFlexibleDate(end.getText(), "End Date"),
                policy.code(), reason.getText().trim(), attachment.getText().trim());
    }

    public static void leavePolicyForm(JFrame owner, Session session, LeaveAndAttendanceService service) {
        JTextField code = text("");
        JTextField name = text("");
        JTextField quota = text("15");
        JTextField carryMax = text("5");
        JComboBox<String> paid = new JComboBox<>(new String[]{"Yes", "No"});
        JComboBox<String> reqDoc = new JComboBox<>(new String[]{"No", "Yes"});
        JComboBox<String> active = new JComboBox<>(new String[]{"Yes", "No"});
        if (!showForm(owner,
                "Add / Update Leave Policy",
                "Define annual quotas, carry-forward limits, paid flag, and document requirement.",
                new String[]{"Code (e.g. STUDY) *", "Display Name *", "Annual Quota (days) *",
                        "Carry Forward Max *", "Paid", "Requires Document", "Active"},
                new JComponent[]{code, name, quota, carryMax, paid, reqDoc, active},
                "Save Policy")) {
            return;
        }
        service.savePolicy(session, code.getText().trim(), name.getText().trim(),
                parseInt(quota.getText(), "Annual Quota"),
                parseInt(carryMax.getText(), "Carry Forward Max"),
                "Yes".equals(paid.getSelectedItem()),
                "Yes".equals(reqDoc.getSelectedItem()),
                "Yes".equals(active.getSelectedItem()));
    }

    public static void adjustLeaveBalanceForm(JFrame owner, Session session, EmployeeDirectoryService dirService,
                                              LeaveAndAttendanceService leaveService) throws Exception {
        JComboBox<EmployeeChoice> empBox = new JComboBox<>(
                dirService.employeeChoices(session, false).toArray(new EmployeeChoice[0]));
        JComboBox<LeavePolicy> policyBox = new JComboBox<>(
                leaveService.activePolicies(session).toArray(new LeavePolicy[0]));
        JTextField year = text(String.valueOf(LocalDate.now().getYear()));
        JTextField delta = text("5");
        JComboBox<String> txType = new JComboBox<>(new String[]{"MANUAL_ADJUSTMENT", "CARRY_FORWARD", "ACCRUAL"});
        JTextField note = text("");
        if (!showForm(owner,
                "Adjust Employee Leave Balance",
                "Records an auditable accrual, carry-forward, or manual balance adjustment.",
                new String[]{"Employee *", "Leave Type *", "Year *", "Delta Days (+/-) *", "Transaction Type *", "Reason Note *"},
                new JComponent[]{empBox, policyBox, year, delta, txType, note},
                "Apply Adjustment")) {
            return;
        }
        EmployeeChoice emp = (EmployeeChoice) empBox.getSelectedItem();
        LeavePolicy pol = (LeavePolicy) policyBox.getSelectedItem();
        if (emp == null || pol == null) {
            throw new IllegalArgumentException("Select an employee and leave type.");
        }
        leaveService.adjustBalance(session, emp.id(), pol.code(), parseInt(year.getText(), "Year"),
                parseInt(delta.getText(), "Delta Days"), (String) txType.getSelectedItem(), note.getText().trim());
    }

    public static void holidayForm(JFrame owner, Session session, LeaveAndAttendanceService service) {
        JTextField date = text(LocalDate.now().toString());
        JTextField name = text("");
        if (!showForm(owner,
                "Add / Update Public Holiday",
                "Public holidays are excluded when calculating employee leave working days.",
                new String[]{"Date (YYYY-MM-DD or DD/MM/YYYY) *", "Holiday Name *"},
                new JComponent[]{date, name},
                "Save Holiday")) {
            return;
        }
        service.saveHoliday(session, ValidationUtils.requireFlexibleDate(date.getText(), "Holiday Date"),
                name.getText().trim());
    }

    public static void attendanceCorrectionForm(JFrame owner, Session session,
                                                LeaveAndAttendanceService service, JTable table) {
        int id = UiTheme.selectedIntId(table);
        JTextField in = text(UiTheme.selectedString(table, 4));
        JTextField out = text(UiTheme.selectedString(table, 5));
        JTextField notes = text(UiTheme.selectedString(table, 10));
        if (!showForm(owner,
                "Correct Attendance #" + id,
                "Correction reason is required and recorded in the audit log.",
                new String[]{"Check-in *", "Check-out (optional)", "Correction Reason *"},
                new JComponent[]{in, out, notes},
                "Save Correction")) {
            return;
        }
        LocalDateTime parsedIn = ValidationUtils.parseFlexibleDateTime(in.getText(), "Check-in");
        if (parsedIn == null) {
            throw new IllegalArgumentException("Check-in timestamp is required.");
        }
        LocalDateTime parsedOut = ValidationUtils.parseFlexibleDateTime(out.getText(), "Check-out");
        service.correctAttendance(session, id, parsedIn, parsedOut, notes.getText().trim());
    }

    public static void shiftForm(JFrame owner, Session session, LeaveAndAttendanceService service, JTable table) {
        int id = UiTheme.selectedIntId(table);
        JTextField name = text(UiTheme.selectedString(table, 1));
        JTextField start = text(UiTheme.selectedString(table, 2));
        JTextField end = text(UiTheme.selectedString(table, 3));
        JTextField grace = text(UiTheme.selectedString(table, 4));
        JTextField breakMins = text(UiTheme.selectedString(table, 5));
        JTextField standard = text(UiTheme.selectedString(table, 6));
        JComboBox<String> overnight = new JComboBox<>(new String[]{"No", "Yes"});
        if ("true".equalsIgnoreCase(UiTheme.selectedString(table, 7))) {
            overnight.setSelectedItem("Yes");
        }
        if (!showForm(owner,
                "Update Work Shift #" + id,
                "Controls late check-in detection, break deduction, overnight shifts, and overtime.",
                new String[]{"Shift Name *", "Start Time (HH:MM:SS) *", "End Time (HH:MM:SS) *",
                        "Grace Minutes *", "Break Minutes *", "Standard Work Minutes *", "Overnight Shift"},
                new JComponent[]{name, start, end, grace, breakMins, standard, overnight},
                "Save Shift")) {
            return;
        }
        service.updateShift(session, id, name.getText().trim(), start.getText().trim(), end.getText().trim(),
                parseInt(grace.getText(), "Grace Minutes"),
                parseInt(breakMins.getText(), "Break Minutes"),
                parseInt(standard.getText(), "Standard Work Minutes"),
                "Yes".equals(overnight.getSelectedItem()));
    }

    public static void editPayrollEntryForm(JFrame owner, Session session,
                                            PayrollAndTalentService service, JTable table) {
        long entryId = UiTheme.selectedLongId(table);
        JTextField allowances = text(UiTheme.selectedString(table, 7));
        JTextField bonuses = text(UiTheme.selectedString(table, 8));
        JTextField otherDeductions = text(UiTheme.selectedString(table, 17));
        JTextField notes = text(UiTheme.selectedString(table, 19));
        if (!showForm(owner,
                "Edit Draft Payroll Entry #" + entryId,
                "Tax, pension, gross pay, and net pay recalculate automatically using configured policies.",
                new String[]{"Allowances *", "Bonuses *", "Other Deductions *", "Notes"},
                new JComponent[]{allowances, bonuses, otherDeductions, notes},
                "Update Entry")) {
            return;
        }
        service.updateDraftPayrollEntry(session, entryId,
                parseMoney(allowances.getText(), "Allowances"),
                parseMoney(bonuses.getText(), "Bonuses"),
                parseMoney(otherDeductions.getText(), "Other Deductions"),
                notes.getText().trim());
    }

    public static void showPayslipDialog(JFrame owner, PayslipDetail payslip) {
        String title = "Payslip — " + payslip.employeeName() + " (" + payslip.year() + "-"
                + String.format("%02d", payslip.month()) + ")";
        String filename = "payslip-" + payslip.employeeCode() + "-"
                + payslip.year() + "-" + String.format("%02d", payslip.month()) + ".html";
        showHtmlReportDialog(owner, title, ReportExportService.renderPayslipHtml(payslip), filename, 700, 600);
    }

    public static void showHtmlReportDialog(JFrame owner, String title, String html, String defaultFilename,
                                            int width, int height) {
        JDialog dialog = new JDialog(owner, title, true);
        JEditorPane pane = new JEditorPane("text/html", html);
        pane.setEditable(false);

        JButton printBtn = UiTheme.primaryButton("Print / Save PDF");
        printBtn.addActionListener(e -> {
            try {
                pane.print();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "Print failed: " + ex.getMessage(),
                        "Print Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        JButton exportHtmlBtn = UiTheme.secondaryButton("Save HTML");
        exportHtmlBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File(defaultFilename));
            if (chooser.showSaveDialog(dialog) == JFileChooser.APPROVE_OPTION) {
                try {
                    Path path = chooser.getSelectedFile().toPath();
                    Files.writeString(path, html, StandardCharsets.UTF_8);
                    JOptionPane.showMessageDialog(dialog, "Saved to " + path);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dialog, "Save failed: " + ex.getMessage(),
                            "Save Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });
        JButton closeBtn = UiTheme.secondaryButton("Close");
        closeBtn.addActionListener(e -> dialog.dispose());

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        footer.setBackground(UiTheme.BG_SURFACE);
        footer.add(exportHtmlBtn);
        footer.add(printBtn);
        footer.add(closeBtn);

        dialog.setLayout(new BorderLayout());
        dialog.add(new JScrollPane(pane), BorderLayout.CENTER);
        dialog.add(footer, BorderLayout.SOUTH);
        dialog.setSize(new Dimension(width, height));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    public static void reviewForm(JFrame owner, Session session, EmployeeDirectoryService dirService,
                                  PayrollAndTalentService talentService) throws Exception {
        JComboBox<EmployeeChoice> empBox = new JComboBox<>(
                dirService.employeeChoices(session, false).toArray(new EmployeeChoice[0]));
        JTextField period = text(LocalDate.now().getYear() + "-Q" + ((LocalDate.now().getMonthValue() - 1) / 3 + 1));
        Integer[] ratings = {5, 4, 3, 2, 1};
        JComboBox<Integer> quality = new JComboBox<>(ratings);
        JComboBox<Integer> productivity = new JComboBox<>(ratings);
        JComboBox<Integer> teamwork = new JComboBox<>(ratings);
        JComboBox<Integer> communication = new JComboBox<>(ratings);
        JComboBox<Integer> punctuality = new JComboBox<>(ratings);
        JTextField goals = text("");
        JTextField strengths = text("");
        JTextField improvements = text("");
        JTextField date = text(LocalDate.now().toString());
        if (!showForm(owner,
                "Submit Structured Performance Review",
                "Evaluates 5 core criteria (1-5). Employee acknowledgement confirms receipt only.",
                new String[]{
                        "Employee *", "Review Period *", "Quality (1-5) *", "Productivity (1-5) *",
                        "Teamwork (1-5) *", "Communication (1-5) *", "Punctuality (1-5) *",
                        "Goals Summary", "Key Strengths", "Areas for Improvement", "Review Date *"
                },
                new JComponent[]{
                        empBox, period, quality, productivity, teamwork, communication, punctuality,
                        goals, strengths, improvements, date
                },
                "Submit Review")) {
            return;
        }
        EmployeeChoice selected = (EmployeeChoice) empBox.getSelectedItem();
        if (selected == null) {
            throw new IllegalArgumentException("Select an employee.");
        }
        talentService.addReview(session, new ReviewInput(
                selected.id(), session.employeeId(), period.getText().trim(),
                (Integer) quality.getSelectedItem(), (Integer) productivity.getSelectedItem(),
                (Integer) teamwork.getSelectedItem(), (Integer) communication.getSelectedItem(),
                (Integer) punctuality.getSelectedItem(), goals.getText().trim(),
                strengths.getText().trim(), improvements.getText().trim(),
                ValidationUtils.requireFlexibleDate(date.getText(), "Review Date")));
    }

    public static void documentForm(JFrame owner, Session session, EmployeeDirectoryService dirService,
                                    PayrollAndTalentService talentService) throws Exception {
        JComboBox<EmployeeChoice> empBox = new JComboBox<>(
                dirService.employeeChoices(session, false).toArray(new EmployeeChoice[0]));
        JComboBox<DocumentType> docType = new JComboBox<>(DocumentType.values());
        JTextField title = text("");
        JTextField pathField = text("");
        JTextField issue = text(LocalDate.now().toString());
        JTextField expiry = text("");
        JTextField notes = text("");
        if (!showForm(owner,
                "Add Employee Document",
                "Documents with expiry dates automatically alert HR within 30 days of expiration.",
                new String[]{
                        "Employee *", "Document Type *", "Title *", "File Path / Reference",
                        "Issue Date (optional)", "Expiry Date (optional)", "Notes"
                },
                new JComponent[]{empBox, docType, title, filePickerPanel(owner, pathField), issue, expiry, notes},
                "Save Document")) {
            return;
        }
        EmployeeChoice selected = (EmployeeChoice) empBox.getSelectedItem();
        if (selected == null) {
            throw new IllegalArgumentException("Select an employee.");
        }
        talentService.addDocument(session, new DocumentInput(
                selected.id(), ((DocumentType) docType.getSelectedItem()).name(),
                title.getText().trim(), pathField.getText().trim(),
                ValidationUtils.parseFlexibleDate(issue.getText(), "Issue Date"),
                ValidationUtils.parseFlexibleDate(expiry.getText(), "Expiry Date"),
                notes.getText().trim()));
    }

    public static void openSelectedDocument(JFrame owner, JTable table) {
        String title = UiTheme.selectedString(table, 4);
        String pathStr = UiTheme.selectedString(table, 5);
        if (pathStr.isBlank()) {
            JOptionPane.showMessageDialog(owner, "No file path recorded for document: " + title);
            return;
        }
        Path path = Path.of(pathStr);
        if (!Files.exists(path)) {
            JOptionPane.showMessageDialog(owner,
                    "Document reference path does not exist locally:\n" + pathStr,
                    "Document Reference", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(path.toFile());
            } else {
                JOptionPane.showMessageDialog(owner, "Document location:\n" + path.toAbsolutePath());
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(owner, "Could not open file: " + ex.getMessage() + "\nPath: " + pathStr);
        }
    }

    public static void approveRegistrationDialog(JFrame owner, Session session, AuthService authService,
                                                 EmployeeDirectoryService dirService, JTable table) throws Exception {
        long requestId = UiTheme.selectedLongId(table);
        String username = UiTheme.selectedString(table, 1);
        String fullName = UiTheme.selectedString(table, 2);
        String requestedRoleRaw = UiTheme.selectedString(table, 6);
        String status = UiTheme.selectedString(table, 7);
        String matchedEmpId = UiTheme.selectedString(table, 8);

        if (!"PENDING".equalsIgnoreCase(status)) {
            throw new IllegalArgumentException("Select a PENDING account request to approve.");
        }

        JComboBox<Role> roleBox = new JComboBox<>(Role.values());
        if (!requestedRoleRaw.isBlank()) {
            roleBox.setSelectedItem(Role.parse(requestedRoleRaw));
        }

        JComboBox<Object> empBox = new JComboBox<>();
        empBox.addItem("(No employee link — ADMIN only)");
        for (EmployeeChoice e : dirService.employeeChoices(session, false)) {
            empBox.addItem(e);
            if (!matchedEmpId.isBlank() && String.valueOf(e.id()).equals(matchedEmpId)) {
                empBox.setSelectedItem(e);
            }
        }
        JTextField note = text("Verified by admin");

        if (!showForm(owner,
                "Approve Account — " + username,
                "Applicant: " + fullName + ". Linking activates their account immediately.",
                new String[]{"Assign Role *", "Link Employee Record *", "Approval Note"},
                new JComponent[]{roleBox, empBox, note},
                "Approve & Activate")) {
            return;
        }
        Integer empId = empBox.getSelectedItem() instanceof EmployeeChoice e ? e.id() : null;
        authService.approveRegistrationRequest(session, requestId, empId,
                (Role) roleBox.getSelectedItem(), note.getText().trim());
    }

    public static void settingForm(JFrame owner, Session session, PayrollAndTalentService service, JTable table) {
        String key = UiTheme.selectedString(table, 0);
        String val = UiTheme.selectedString(table, 1);
        String desc = UiTheme.selectedString(table, 2);
        JTextField valueField = text(val);
        JTextField descField = text(desc);
        if (!showForm(owner,
                "Update Setting — " + key,
                "Changes apply immediately to payroll, pension, currency, and reports.",
                new String[]{"Value *", "Description"},
                new JComponent[]{valueField, descField},
                "Save Setting")) {
            return;
        }
        service.saveSetting(session, key, valueField.getText().trim(), descField.getText().trim());
    }

    public static void taxBracketForm(JFrame owner, Session session, PayrollAndTalentService service,
                                      JTable table, boolean edit) {
        Integer id = edit ? UiTheme.selectedIntId(table) : null;
        JTextField minField = text(edit ? UiTheme.selectedString(table, 1) : "0.00");
        JTextField maxField = text(edit ? UiTheme.selectedString(table, 2) : "");
        JTextField rateField = text(edit ? UiTheme.selectedString(table, 3) : "10.00");
        JTextField dedField = text(edit ? UiTheme.selectedString(table, 4) : "0.00");
        JComboBox<String> activeBox = new JComboBox<>(new String[]{"Yes", "No"});
        if (edit && "false".equalsIgnoreCase(UiTheme.selectedString(table, 5))) {
            activeBox.setSelectedItem("No");
        }
        if (!showForm(owner,
                edit ? "Edit Tax Bracket #" + id : "Add Tax Bracket",
                "Formula: Tax = (Gross * Rate% / 100) - DeductionAmount. Leave Max Income blank for top bracket.",
                new String[]{"Min Income *", "Max Income (blank = open-ended)", "Rate Percent (0-100) *",
                        "Deduction Amount *", "Active"},
                new JComponent[]{minField, maxField, rateField, dedField, activeBox},
                "Save Tax Bracket")) {
            return;
        }
        BigDecimal maxIncome = maxField.getText().isBlank() ? null : parseMoney(maxField.getText(), "Max Income");
        service.saveTaxBracket(session, id,
                parseMoney(minField.getText(), "Min Income"),
                maxIncome,
                parseMoney(rateField.getText(), "Rate Percent"),
                parseMoney(dedField.getText(), "Deduction Amount"),
                "Yes".equals(activeBox.getSelectedItem()));
    }

    public static void announcementForm(JFrame owner, Session session, PayrollAndTalentService service) {
        JTextField titleField = text("");
        JTextField bodyField = text("");
        JComboBox<String> audienceBox = new JComboBox<>(new String[]{"ALL", "STAFF", "MANAGER", "HR", "ADMIN"});
        JTextField publishField = text(LocalDate.now().toString());
        JTextField expiryField = text("");
        if (!showForm(owner,
                "Publish Organization Announcement",
                "Visible to the selected audience between Publish Date and Expiry Date.",
                new String[]{"Title *", "Message *", "Audience *", "Publish Date *", "Expiry Date (optional)"},
                new JComponent[]{titleField, bodyField, audienceBox, publishField, expiryField},
                "Publish")) {
            return;
        }
        service.publishAnnouncement(session, titleField.getText().trim(), bodyField.getText().trim(),
                (String) audienceBox.getSelectedItem(),
                ValidationUtils.requireFlexibleDate(publishField.getText(), "Publish Date"),
                ValidationUtils.parseFlexibleDate(expiryField.getText(), "Expiry Date"));
    }
}
