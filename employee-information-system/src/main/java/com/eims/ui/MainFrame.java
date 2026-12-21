package com.eims.ui;

import com.eims.config.SchemaInspector;
import com.eims.model.CoreModels.DepartmentChoice;
import com.eims.model.CoreModels.Session;
import com.eims.model.CoreModels.TableData;
import com.eims.model.Enums.Role;
import com.eims.model.HrModels.PayslipDetail;
import com.eims.service.AuthService;
import com.eims.service.EmployeeDirectoryService;
import com.eims.service.LeaveAndAttendanceService;
import com.eims.service.PayrollAndTalentService;
import com.eims.service.ReportExportService;
import com.eims.service.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/**
 * Main workspace window implementing all EIS v2.0 Blueprint modules, roles, workflows, and reports.
 */
public final class MainFrame extends JFrame {
    private static final String CARD_DASHBOARD = "DASHBOARD";
    private static final String CARD_PROFILE = "PROFILE";
    private static final String CARD_TABLE = "TABLE";

    private final Session session;
    private final AuthService authService = new AuthService();
    private final EmployeeDirectoryService directoryService = new EmployeeDirectoryService();
    private final LeaveAndAttendanceService leaveAttendanceService = new LeaveAndAttendanceService();
    private final PayrollAndTalentService payrollTalentService = new PayrollAndTalentService();

    private final JPanel sidebar = new JPanel();
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();
    private final CardLayout contentCards = new CardLayout();
    private final JPanel contentPanel = new JPanel(contentCards);
    private final DashboardPanel dashboardPanel;
    private final ProfilePanel profilePanel = new ProfilePanel();
    private final JTable table = new JTable();

    private final JLabel viewTitleLabel = new JLabel("Dashboard");
    private final JLabel viewSubtitleLabel = new JLabel("");
    private final JLabel statusLabel = new JLabel("Ready");
    private final JTextField searchField = new JTextField(18);
    private final JPanel contextControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    private final JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));

    // Context filters & pagination controls
    private final JComboBox<String> dashDeptFilter = new JComboBox<>(new String[]{"ALL"});
    private final JCheckBox includeTerminatedCheck = new JCheckBox("Show terminated");
    private final JComboBox<String> leaveSubView = new JComboBox<>(
            new String[]{"Requests", "My Balances", "Balance Ledger", "Leave Policies", "Public Holidays"});
    private final JComboBox<String> leaveStatusFilter = new JComboBox<>(
            new String[]{"ALL", "PENDING_MANAGER", "PENDING_HR", "APPROVED", "REJECTED_MANAGER", "REJECTED_HR", "CANCELLED"});
    private final JComboBox<String> attendanceSubView = new JComboBox<>(
            new String[]{"Daily Logs", "Monthly Summary", "Work Shifts"});
    private final JTextField attFromField = new JTextField(LocalDate.now().withDayOfMonth(1).toString(), 9);
    private final JTextField attToField = new JTextField(LocalDate.now().toString(), 9);
    private final JComboBox<String> payrollSubView = new JComboBox<>(new String[]{"Payroll Entries", "Payroll Runs"});
    private final JTextField payYearField = new JTextField(String.valueOf(LocalDate.now().getYear()), 5);
    private final JTextField payMonthField = new JTextField(String.valueOf(LocalDate.now().getMonthValue()), 3);
    private final JComboBox<String> commsSubView = new JComboBox<>(
            new String[]{"Notifications", "Unread Only", "Announcements"});
    private final JComboBox<String> settingsSubView = new JComboBox<>(
            new String[]{"Organization & Policy Settings", "Ethiopian Tax Brackets"});
    private final JComboBox<String> auditFilter = new JComboBox<>(
            new String[]{"ALL", "EMPLOYEE_CREATED", "EMPLOYEE_UPDATED", "EMPLOYEE_OFFBOARDED",
                    "SALARY_REVISED", "DEPARTMENT_CREATED", "DEPARTMENT_DELETED",
                    "LEAVE_REQUESTED", "LEAVE_APPROVED", "LEAVE_BALANCE_ADJUSTED",
                    "CHECK_IN", "CHECK_OUT", "ATTENDANCE_CORRECTED", "ATTENDANCE_MISSED_FLAGGED",
                    "PAYROLL_GENERATED", "PAYROLL_ENTRY_UPDATED", "PAYROLL_FINALIZED",
                    "PERFORMANCE_REVIEW_ADDED", "DOCUMENT_ADDED",
                    "ACCOUNT_REQUEST_SUBMITTED", "ACCOUNT_REQUEST_APPROVED", "ACCOUNT_REQUEST_REJECTED",
                    "SETTING_UPDATED", "TAX_BRACKET_SAVED", "ANNOUNCEMENT_PUBLISHED",
                    "ACCOUNT_UPDATED", "PASSWORD_CHANGED"});
    private final JComboBox<String> accountReqFilter = new JComboBox<>(
            new String[]{"PENDING", "ALL", "APPROVED", "REJECTED"});

    private int auditPage = 0;
    private static final int AUDIT_PAGE_SIZE = 50;

    private String currentView = "Dashboard";

    public MainFrame(Session session) {
        super("Employee Information System — " + session.username() + " (" + session.role() + ")");
        this.session = session;
        this.dashboardPanel = new DashboardPanel(session, this::switchView);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1320, 800);
        setMinimumSize(new Dimension(1060, 680));
        setLocationRelativeTo(null);

        UiTheme.styleTable(table);
        setJMenuBar(buildMenuBar());
        setContentPane(buildLayout());
        wireControlListeners();

        loadDashboardDepartmentFilter();
        checkSchemaReadiness();
        switchView("Dashboard");
    }

    private void loadDashboardDepartmentFilter() {
        if (!session.hasRole(Role.ADMIN, Role.HR)) {
            return;
        }
        try {
            dashDeptFilter.removeAllItems();
            dashDeptFilter.addItem("ALL");
            for (DepartmentChoice d : directoryService.departmentChoices(session)) {
                dashDeptFilter.addItem(d.name());
            }
        } catch (Exception ignored) {
            // Leave ALL if departments table not yet migrated.
        }
    }

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();
        JMenu account = new JMenu("Account");
        JMenuItem changePassword = new JMenuItem("Change password");
        changePassword.addActionListener(e -> new ChangePasswordDialog(this, session, authService).setVisible(true));
        JMenuItem logout = new JMenuItem("Log out");
        logout.addActionListener(e -> {
            new LoginFrame().setVisible(true);
            dispose();
        });
        account.add(changePassword);
        account.add(logout);

        JMenu system = new JMenu("System");
        JMenuItem schemaCheck = new JMenuItem("Check database schema status");
        schemaCheck.addActionListener(e -> showSchemaDetails());
        system.add(schemaCheck);

        bar.add(account);
        bar.add(system);
        return bar;
    }

    private JPanel buildLayout() {
        JPanel root = new JPanel(new BorderLayout());

        sidebar.setBackground(UiTheme.SIDEBAR_BG);
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(BorderFactory.createEmptyBorder(16, 12, 16, 12));

        JLabel brand = new JLabel("EIS Workspace");
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font("SansSerif", Font.BOLD, 18));
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(brand);

        JLabel roleTag = new JLabel(session.username() + " · " + session.role());
        roleTag.setForeground(UiTheme.SIDEBAR_MUTED);
        roleTag.setFont(UiTheme.FONT_SMALL);
        roleTag.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(roleTag);
        sidebar.add(Box.createVerticalStrut(12));

        addSectionHeader("OVERVIEW");
        addNavItem("Dashboard", "◈  Dashboard");
        if (session.employeeId() != null) {
            addNavItem("My Profile", "◉  My Profile");
        }
        addNavItem("Notifications & Announcements", "✉  Notifications");

        if (session.hasRole(Role.ADMIN, Role.HR)) {
            addSectionHeader("PEOPLE");
            addNavItem("Employees", "◆  Employees");
            addNavItem("Departments", "▣  Departments");
            addNavItem("Salary History", "◈  Salary History");
        }
        addNavItem("Documents", "▤  Documents");

        addSectionHeader("TIME & LEAVE");
        addNavItem("Attendance & Shifts", "◴  Attendance & Shifts");
        addNavItem("Leave & Holidays", "◷  Leave & Holidays");

        addSectionHeader("PAYROLL & PERFORMANCE");
        addNavItem("Payroll & Payslips", "▤  Payroll & Payslips");
        addNavItem("Performance Reviews", "★  Performance Reviews");

        if (session.hasRole(Role.ADMIN, Role.HR)) {
            addSectionHeader("ADMINISTRATION");
            if (session.hasRole(Role.ADMIN)) {
                addNavItem("Account Requests", "✓  Account Requests");
                addNavItem("Accounts", "⚙  Accounts");
                addNavItem("Unlinked Accounts", "◌  Unlinked Accounts");
            }
            addNavItem("Audit Log", "≡  Audit Log");
            addNavItem("System Settings", "⚙  System Settings");
        }
        sidebar.add(Box.createVerticalGlue());

        JScrollPane sidebarScroll = new JScrollPane(sidebar);
        sidebarScroll.setBorder(null);
        sidebarScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sidebarScroll.setPreferredSize(new Dimension(240, 0));

        // Top toolbar
        JPanel topArea = new JPanel(new BorderLayout());
        topArea.setBackground(Color.WHITE);
        topArea.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.BORDER_COLOR));

        JPanel topPrimary = new JPanel(new BorderLayout());
        topPrimary.setOpaque(false);
        topPrimary.setBorder(BorderFactory.createEmptyBorder(12, 18, 8, 18));

        JPanel titleStack = new JPanel();
        titleStack.setOpaque(false);
        titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));
        viewTitleLabel.setFont(UiTheme.FONT_TITLE);
        viewTitleLabel.setForeground(UiTheme.TEXT_PRIMARY);
        viewSubtitleLabel.setFont(UiTheme.FONT_SMALL);
        viewSubtitleLabel.setForeground(UiTheme.TEXT_MUTED);
        titleStack.add(viewTitleLabel);
        titleStack.add(viewSubtitleLabel);
        topPrimary.add(titleStack, BorderLayout.WEST);

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        searchPanel.setOpaque(false);
        JLabel searchLbl = new JLabel("Search:");
        searchLbl.setFont(UiTheme.FONT_BOLD);
        searchLbl.setForeground(UiTheme.TEXT_SECONDARY);
        searchPanel.add(searchLbl);
        UiTheme.styleField(searchField);
        searchField.setPreferredSize(new Dimension(220, 34));
        searchPanel.add(searchField);
        JButton filterBtn = UiTheme.secondaryButton("Filter");
        filterBtn.addActionListener(e -> UiTheme.applyFilter(table, searchField.getText()));
        JButton refreshBtn = UiTheme.primaryButton("Refresh");
        refreshBtn.addActionListener(e -> refreshCurrentView());
        searchPanel.add(filterBtn);
        searchPanel.add(refreshBtn);
        topPrimary.add(searchPanel, BorderLayout.EAST);

        contextControls.setOpaque(false);
        contextControls.setBorder(BorderFactory.createEmptyBorder(0, 14, 8, 14));

        topArea.add(topPrimary, BorderLayout.NORTH);
        topArea.add(contextControls, BorderLayout.SOUTH);

        // Center content
        contentPanel.setBackground(UiTheme.BG_SURFACE);
        contentPanel.add(dashboardPanel, CARD_DASHBOARD);
        contentPanel.add(profilePanel, CARD_PROFILE);

        JPanel tableCard = new JPanel(new BorderLayout());
        tableCard.setBackground(Color.WHITE);
        tableCard.setBorder(BorderFactory.createLineBorder(UiTheme.BORDER_COLOR, 1, true));
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(null);
        tableScroll.getViewport().setBackground(Color.WHITE);
        tableCard.add(tableScroll, BorderLayout.CENTER);

        JPanel tableWrapper = new JPanel(new BorderLayout());
        tableWrapper.setBackground(UiTheme.BG_SURFACE);
        tableWrapper.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        tableWrapper.add(tableCard, BorderLayout.CENTER);
        contentPanel.add(tableWrapper, CARD_TABLE);

        // Bottom actions + status
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(Color.WHITE);
        bottom.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.BORDER_COLOR));
        actionBar.setOpaque(false);
        actionBar.setBorder(BorderFactory.createEmptyBorder(4, 10, 2, 10));
        bottom.add(actionBar, BorderLayout.CENTER);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 16, 6, 16));
        statusLabel.setForeground(UiTheme.TEXT_MUTED);
        statusLabel.setFont(UiTheme.FONT_SMALL);
        bottom.add(statusLabel, BorderLayout.SOUTH);

        JPanel workspace = new JPanel(new BorderLayout());
        workspace.add(topArea, BorderLayout.NORTH);
        workspace.add(contentPanel, BorderLayout.CENTER);
        workspace.add(bottom, BorderLayout.SOUTH);

        root.add(sidebarScroll, BorderLayout.WEST);
        root.add(workspace, BorderLayout.CENTER);
        return root;
    }

    private void addSectionHeader(String title) {
        sidebar.add(Box.createVerticalStrut(10));
        JLabel lbl = new JLabel(title);
        lbl.setForeground(UiTheme.SIDEBAR_MUTED);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 10));
        lbl.setBorder(BorderFactory.createEmptyBorder(2, 10, 4, 8));
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(lbl);
    }

    private void addNavItem(String key, String label) {
        JButton btn = new JButton(label) {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                g.setColor(getBackground());
                g.fillRect(0, 0, getWidth(), getHeight());
                super.paintComponent(g);
            }
        };
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setMaximumSize(new Dimension(214, 36));
        btn.setPreferredSize(new Dimension(214, 36));
        btn.setFocusPainted(false);
        btn.setBorderPainted(true);
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);
        btn.setBackground(UiTheme.SIDEBAR_BG);
        btn.setForeground(UiTheme.SIDEBAR_TEXT);
        btn.setFont(UiTheme.FONT_BODY);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 10));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.addActionListener(e -> switchView(key));
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!key.equals(currentView)) {
                    btn.setBackground(UiTheme.SIDEBAR_HOVER);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!key.equals(currentView)) {
                    btn.setBackground(UiTheme.SIDEBAR_BG);
                }
            }
        });
        navButtons.put(key, btn);
        sidebar.add(btn);
        sidebar.add(Box.createVerticalStrut(2));
    }

    private void wireControlListeners() {
        searchField.addActionListener(e -> UiTheme.applyFilter(table, searchField.getText()));
        dashDeptFilter.addActionListener(e -> refreshCurrentView());
        includeTerminatedCheck.addActionListener(e -> refreshCurrentView());
        leaveSubView.addActionListener(e -> refreshCurrentView());
        leaveStatusFilter.addActionListener(e -> refreshCurrentView());
        attendanceSubView.addActionListener(e -> refreshCurrentView());
        payrollSubView.addActionListener(e -> refreshCurrentView());
        commsSubView.addActionListener(e -> refreshCurrentView());
        settingsSubView.addActionListener(e -> refreshCurrentView());
        auditFilter.addActionListener(e -> {
            auditPage = 0;
            refreshCurrentView();
        });
        accountReqFilter.addActionListener(e -> refreshCurrentView());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    handleDoubleClick();
                }
            }
        });
    }

    private void handleDoubleClick() {
        try {
            switch (currentView) {
                case "Employees" -> HrDialogs.showEmployeeFullProfileDialog(
                        this, session, directoryService, leaveAttendanceService, payrollTalentService, table);
                case "Departments" -> {
                    HrDialogs.departmentForm(this, session, directoryService, table, true);
                    refreshCurrentView();
                }
                case "Payroll & Payslips" -> {
                    if ("Payroll Entries".equals(payrollSubView.getSelectedItem())
                            || !session.hasRole(Role.ADMIN, Role.HR)) {
                        PayslipDetail payslip = payrollTalentService.payslip(session, UiTheme.selectedLongId(table));
                        HrDialogs.showPayslipDialog(this, payslip);
                    }
                }
                case "Documents" -> HrDialogs.openSelectedDocument(this, table);
                case "Account Requests" -> {
                    HrDialogs.approveRegistrationDialog(this, session, authService, directoryService, table);
                    refreshCurrentView();
                }
                default -> {
                    // No default double-click action on this view.
                }
            }
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void switchView(String view) {
        this.currentView = view;
        viewTitleLabel.setText(view);
        viewSubtitleLabel.setText(subtitleFor(view));
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean active = entry.getKey().equals(view);
            JButton btn = entry.getValue();
            btn.setBackground(active ? UiTheme.SIDEBAR_ACTIVE : UiTheme.SIDEBAR_BG);
            btn.setForeground(active ? Color.WHITE : UiTheme.SIDEBAR_TEXT);
            btn.setFont(active ? UiTheme.FONT_BOLD : UiTheme.FONT_BODY);
            btn.setBorder(active
                    ? BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(0, 4, 0, 0, UiTheme.PRIMARY),
                            BorderFactory.createEmptyBorder(5, 8, 5, 10))
                    : BorderFactory.createEmptyBorder(5, 12, 5, 10));
        }
        refreshCurrentView();
    }

    private static String subtitleFor(String view) {
        return switch (view) {
            case "Dashboard" -> "Role-specific KPIs, quick actions, visual breakdown, and action inbox";
            case "My Profile" -> "Your personal HR profile, photo, reporting manager, and current leave balances";
            case "Notifications & Announcements" -> "Personal notifications inbox and organization-wide HR announcements";
            case "Employees" -> "Employee directory, tabbed full profiles, salary revisions, and offboarding (double-click to inspect)";
            case "Departments" -> "Departments, descriptions, locations, budgets, heads, and dependency-safe deletion";
            case "Salary History" -> "Effective-dated compensation history used for payroll calculations";
            case "Leave & Holidays" -> "Leave requests, two-stage approvals, balance ledger, policies, and public holidays";
            case "Attendance & Shifts" -> "Check-in/out logs, break-aware work hours, missed check-out flagging, and shift rules";
            case "Payroll & Payslips" -> "Configurable Ethiopian tax/pension payroll runs, bonuses, finalization, and printable payslips";
            case "Performance Reviews" -> "5-criteria structured appraisals (1-5) and employee acknowledgement of receipt";
            case "Documents" -> "Contracts, IDs, certificates, and experience letters with expiry tracking (double-click to open)";
            case "Account Requests" -> "Verify and approve employee self-registrations before allowing sign-in";
            case "Accounts" -> "Create, link, disable, or reset login accounts";
            case "Unlinked Accounts" -> "Legacy login rows awaiting administrator linking";
            case "Audit Log" -> "Paginated security and HR activity trail with module, outcome, and change details";
            case "System Settings" -> "Organization settings, pension rates, working-day divisors, and configurable tax brackets";
            default -> "";
        };
    }

    private void refreshCurrentView() {
        configureContextControls();
        configureActions();
        try {
            if ("Dashboard".equals(currentView)) {
                contentCards.show(contentPanel, CARD_DASHBOARD);
                String deptFilter = session.hasRole(Role.ADMIN, Role.HR)
                        ? (String) dashDeptFilter.getSelectedItem() : "ALL";
                dashboardPanel.updateMetrics(payrollTalentService.dashboard(session, deptFilter));
                statusLabel.setText("Dashboard refreshed.");
                return;
            }
            if ("My Profile".equals(currentView)) {
                contentCards.show(contentPanel, CARD_PROFILE);
                profilePanel.updateProfile(
                        directoryService.myProfile(session),
                        leaveAttendanceService.myBalances(session, LocalDate.now().getYear()));
                statusLabel.setText("Profile refreshed.");
                return;
            }
            contentCards.show(contentPanel, CARD_TABLE);
            TableData data = fetchTableData();
            UiTheme.populateTable(table, data);
            UiTheme.applyFilter(table, searchField.getText());
            statusLabel.setText(currentView + " — " + table.getRowCount() + " visible record(s).");
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private TableData fetchTableData() throws Exception {
        return switch (currentView) {
            case "Employees" -> directoryService.employees(session, includeTerminatedCheck.isSelected());
            case "Departments" -> directoryService.departments(session);
            case "Salary History" -> directoryService.salaryHistory(session, null);
            case "Notifications & Announcements" -> switch ((String) commsSubView.getSelectedItem()) {
                case "Unread Only" -> payrollTalentService.notifications(session, true);
                case "Announcements" -> payrollTalentService.announcements(session);
                default -> payrollTalentService.notifications(session, false);
            };
            case "Leave & Holidays" -> switch ((String) leaveSubView.getSelectedItem()) {
                case "My Balances" -> leaveAttendanceService.myBalances(session, LocalDate.now().getYear());
                case "Balance Ledger" -> leaveAttendanceService.balanceTransactions(session, null);
                case "Leave Policies" -> leaveAttendanceService.policiesTable(session);
                case "Public Holidays" -> leaveAttendanceService.holidays(session);
                default -> leaveAttendanceService.leaveRequests(session, (String) leaveStatusFilter.getSelectedItem());
            };
            case "Attendance & Shifts" -> switch ((String) attendanceSubView.getSelectedItem()) {
                case "Monthly Summary" -> leaveAttendanceService.monthlyAttendanceSummary(
                        session, LocalDate.now().getYear(), LocalDate.now().getMonthValue());
                case "Work Shifts" -> leaveAttendanceService.shifts(session);
                default -> leaveAttendanceService.attendance(
                        session,
                        ValidationUtils.requireFlexibleDate(attFromField.getText(), "From Date"),
                        ValidationUtils.requireFlexibleDate(attToField.getText(), "To Date"));
            };
            case "Payroll & Payslips" -> {
                int year = Integer.parseInt(payYearField.getText().trim());
                int month = Integer.parseInt(payMonthField.getText().trim());
                yield "Payroll Runs".equals(payrollSubView.getSelectedItem())
                        ? payrollTalentService.payrollRuns(session)
                        : payrollTalentService.payrollEntries(session, year, month);
            }
            case "Performance Reviews" -> payrollTalentService.reviews(session);
            case "Documents" -> payrollTalentService.documents(session);
            case "Account Requests" -> authService.registrationRequests(session, (String) accountReqFilter.getSelectedItem());
            case "Accounts" -> authService.accounts(session);
            case "Unlinked Accounts" -> authService.legacyAccounts(session);
            case "Audit Log" -> payrollTalentService.auditEvents(
                    session, (String) auditFilter.getSelectedItem(), auditPage, AUDIT_PAGE_SIZE);
            case "System Settings" -> "Ethiopian Tax Brackets".equals(settingsSubView.getSelectedItem())
                    ? payrollTalentService.taxBrackets(session)
                    : payrollTalentService.settings(session);
            default -> throw new IllegalArgumentException("Unknown view: " + currentView);
        };
    }

    private void configureContextControls() {
        contextControls.removeAll();
        switch (currentView) {
            case "Dashboard" -> {
                if (session.hasRole(Role.ADMIN, Role.HR)) {
                    contextControls.add(new JLabel("Department scope:"));
                    contextControls.add(dashDeptFilter);
                }
            }
            case "Employees" -> contextControls.add(includeTerminatedCheck);
            case "Notifications & Announcements" -> {
                contextControls.add(new JLabel("Section:"));
                contextControls.add(commsSubView);
            }
            case "Leave & Holidays" -> {
                contextControls.add(new JLabel("Section:"));
                contextControls.add(leaveSubView);
                if ("Requests".equals(leaveSubView.getSelectedItem())) {
                    contextControls.add(new JLabel("Status:"));
                    contextControls.add(leaveStatusFilter);
                }
            }
            case "Attendance & Shifts" -> {
                contextControls.add(new JLabel("Section:"));
                contextControls.add(attendanceSubView);
                if ("Daily Logs".equals(attendanceSubView.getSelectedItem())) {
                    contextControls.add(new JLabel("From:"));
                    contextControls.add(attFromField);
                    contextControls.add(new JLabel("To:"));
                    contextControls.add(attToField);
                    JButton applyDates = UiTheme.secondaryButton("Apply Range");
                    applyDates.addActionListener(e -> refreshCurrentView());
                    contextControls.add(applyDates);
                }
            }
            case "Payroll & Payslips" -> {
                if (session.hasRole(Role.ADMIN, Role.HR)) {
                    contextControls.add(new JLabel("Section:"));
                    contextControls.add(payrollSubView);
                    contextControls.add(new JLabel("Year:"));
                    contextControls.add(payYearField);
                    contextControls.add(new JLabel("Month:"));
                    contextControls.add(payMonthField);
                    JButton loadPeriod = UiTheme.secondaryButton("Load Period");
                    loadPeriod.addActionListener(e -> refreshCurrentView());
                    contextControls.add(loadPeriod);
                } else {
                    contextControls.add(new JLabel("Showing your finalized payslips"));
                }
            }
            case "Audit Log" -> {
                contextControls.add(new JLabel("Action:"));
                contextControls.add(auditFilter);
                JButton prevBtn = UiTheme.secondaryButton("← Prev");
                prevBtn.setEnabled(auditPage > 0);
                prevBtn.addActionListener(e -> {
                    if (auditPage > 0) {
                        auditPage--;
                        refreshCurrentView();
                    }
                });
                JButton nextBtn = UiTheme.secondaryButton("Next →");
                nextBtn.addActionListener(e -> {
                    auditPage++;
                    refreshCurrentView();
                });
                contextControls.add(prevBtn);
                contextControls.add(new JLabel("Page " + (auditPage + 1)));
                contextControls.add(nextBtn);
            }
            case "System Settings" -> {
                contextControls.add(new JLabel("Section:"));
                contextControls.add(settingsSubView);
            }
            case "Account Requests" -> {
                contextControls.add(new JLabel("Status:"));
                contextControls.add(accountReqFilter);
            }
            default -> {
                // No extra context filters for this view.
            }
        }
        contextControls.revalidate();
        contextControls.repaint();
    }

    private void configureActions() {
        actionBar.removeAll();
        switch (currentView) {
            case "My Profile" -> {
                addSuccessAction("Check In Today", () -> leaveAttendanceService.checkIn(session));
                addAction("Check Out Today", false, () -> leaveAttendanceService.checkOut(session));
                addAction("Request Leave", true, () -> HrDialogs.leaveRequestForm(this, session, leaveAttendanceService));
                addAction("Change Password", false,
                        () -> new ChangePasswordDialog(this, session, authService).setVisible(true));
            }
            case "Notifications & Announcements" -> {
                String sub = (String) commsSubView.getSelectedItem();
                if ("Announcements".equals(sub)) {
                    if (session.hasRole(Role.ADMIN, Role.HR)) {
                        addAction("Publish Announcement", true,
                                () -> HrDialogs.announcementForm(this, session, payrollTalentService));
                        addDangerAction("Delete Selected", () -> payrollTalentService.deleteAnnouncement(
                                session, UiTheme.selectedLongId(table)));
                    }
                } else {
                    addAction("Mark Selected Read", true, () -> payrollTalentService.markNotificationRead(
                            session, UiTheme.selectedLongId(table)));
                    addAction("Mark All Read", false, () -> payrollTalentService.markAllNotificationsRead(session));
                }
            }
            case "Employees" -> {
                addAction("Add Employee", true, () -> HrDialogs.employeeForm(this, session, directoryService, table, false));
                addAction("Full Profile (Tabs)", false, () -> HrDialogs.showEmployeeFullProfileDialog(
                        this, session, directoryService, leaveAttendanceService, payrollTalentService, table));
                addAction("Edit Employee", false, () -> HrDialogs.employeeForm(this, session, directoryService, table, true));
                addAction("Edit HR Profile", false, () -> HrDialogs.profileForm(this, session, directoryService, table));
                addAction("Revise Salary", false, () -> HrDialogs.salaryRevisionForm(this, session, directoryService, table));
                addAction("Offboard", false, () -> HrDialogs.offboardForm(this, session, directoryService, table));
                addDangerAction("Hard Delete", () -> {
                    int id = UiTheme.selectedIntId(table);
                    if (JOptionPane.showConfirmDialog(this,
                            "Permanently delete employee #" + id + "? Employees with history must use Offboard.",
                            "Confirm Delete", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                        directoryService.deleteEmployee(session, id);
                    }
                });
            }
            case "Departments" -> {
                addAction("Add Department", true, () -> HrDialogs.departmentForm(this, session, directoryService, table, false));
                addAction("Edit Department", false, () -> HrDialogs.departmentForm(this, session, directoryService, table, true));
                addDangerAction("Delete Department", () -> {
                    int id = UiTheme.selectedIntId(table);
                    if (JOptionPane.showConfirmDialog(this,
                            "Delete department #" + id + "? Fails safely if any employees reference it.",
                            "Confirm Delete", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                        directoryService.deleteDepartment(session, id);
                    }
                });
            }
            case "Leave & Holidays" -> {
                String sub = (String) leaveSubView.getSelectedItem();
                if ("Requests".equals(sub)) {
                    if (session.employeeId() != null) {
                        addAction("Request Leave", true, () -> HrDialogs.leaveRequestForm(this, session, leaveAttendanceService));
                        addAction("Cancel Selected", false, () -> leaveAttendanceService.cancelLeave(session, UiTheme.selectedIntId(table)));
                    }
                    if (session.hasRole(Role.ADMIN, Role.HR, Role.MANAGER)) {
                        addSuccessAction("Approve Selected", () -> {
                            String note = JOptionPane.showInputDialog(this, "Optional approval note:", "");
                            if (note != null) {
                                leaveAttendanceService.decideLeave(session, UiTheme.selectedIntId(table), true, note);
                            }
                        });
                        addDangerAction("Reject Selected", () -> {
                            String note = JOptionPane.showInputDialog(this, "Rejection reason (required):", "");
                            if (note != null) {
                                leaveAttendanceService.decideLeave(session, UiTheme.selectedIntId(table), false, note);
                            }
                        });
                    }
                } else if ("Balance Ledger".equals(sub) && session.hasRole(Role.ADMIN, Role.HR)) {
                    addAction("Adjust Employee Balance", true,
                            () -> HrDialogs.adjustLeaveBalanceForm(this, session, directoryService, leaveAttendanceService));
                } else if ("Leave Policies".equals(sub) && session.hasRole(Role.ADMIN, Role.HR)) {
                    addAction("Add / Update Policy", true, () -> HrDialogs.leavePolicyForm(this, session, leaveAttendanceService));
                } else if ("Public Holidays".equals(sub) && session.hasRole(Role.ADMIN, Role.HR)) {
                    addAction("Add / Update Holiday", true, () -> HrDialogs.holidayForm(this, session, leaveAttendanceService));
                    addDangerAction("Delete Selected Holiday", () -> leaveAttendanceService.deleteHoliday(
                            session, ValidationUtils.requireFlexibleDate(UiTheme.selectedString(table, 0), "Holiday Date")));
                }
            }
            case "Attendance & Shifts" -> {
                String sub = (String) attendanceSubView.getSelectedItem();
                if ("Daily Logs".equals(sub)) {
                    if (session.employeeId() != null) {
                        addSuccessAction("Check In", () -> leaveAttendanceService.checkIn(session));
                        addAction("Check Out", false, () -> leaveAttendanceService.checkOut(session));
                    }
                    if (session.hasRole(Role.ADMIN, Role.HR)) {
                        addAction("Correct Selected", false,
                                () -> HrDialogs.attendanceCorrectionForm(this, session, leaveAttendanceService, table));
                        addAction("Flag Missed Check-Outs", false, () -> {
                            int count = leaveAttendanceService.flagMissedCheckouts(session);
                            JOptionPane.showMessageDialog(this, "Flagged " + count + " past open attendance record(s).");
                        });
                    }
                } else if ("Work Shifts".equals(sub) && session.hasRole(Role.ADMIN, Role.HR)) {
                    addAction("Update Shift", true, () -> HrDialogs.shiftForm(this, session, leaveAttendanceService, table));
                }
            }
            case "Payroll & Payslips" -> {
                if (session.hasRole(Role.ADMIN, Role.HR)) {
                    addAction("Generate / Refresh Draft", true, () -> {
                        int year = Integer.parseInt(payYearField.getText().trim());
                        int month = Integer.parseInt(payMonthField.getText().trim());
                        payrollTalentService.generatePayrollRun(session, year, month);
                        payrollSubView.setSelectedItem("Payroll Entries");
                    });
                    if ("Payroll Entries".equals(payrollSubView.getSelectedItem())) {
                        addAction("Edit Draft Entry", false,
                                () -> HrDialogs.editPayrollEntryForm(this, session, payrollTalentService, table));
                    }
                    addSuccessAction("Finalize Run", () -> {
                        int year = Integer.parseInt(payYearField.getText().trim());
                        int month = Integer.parseInt(payMonthField.getText().trim());
                        if (JOptionPane.showConfirmDialog(this,
                                "Finalize payroll for " + year + "-" + String.format("%02d", month)
                                        + "? Finalized payroll cannot be edited.",
                                "Finalize Payroll", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                            payrollTalentService.finalizePayrollRun(session, year, month);
                        }
                    });
                }
                if ("Payroll Entries".equals(payrollSubView.getSelectedItem()) || !session.hasRole(Role.ADMIN, Role.HR)) {
                    addAction("View / Print Payslip", false, () -> {
                        PayslipDetail payslip = payrollTalentService.payslip(session, UiTheme.selectedLongId(table));
                        HrDialogs.showPayslipDialog(this, payslip);
                    });
                }
            }
            case "Performance Reviews" -> {
                if (session.hasRole(Role.ADMIN, Role.HR, Role.MANAGER)) {
                    addAction("Submit Review", true, () -> HrDialogs.reviewForm(this, session, directoryService, payrollTalentService));
                }
                if (session.employeeId() != null) {
                    addSuccessAction("Acknowledge Receipt",
                            () -> payrollTalentService.acknowledgeReview(session, UiTheme.selectedLongId(table)));
                }
            }
            case "Documents" -> {
                addAction("Open / Inspect Document", false, () -> HrDialogs.openSelectedDocument(this, table));
                if (session.hasRole(Role.ADMIN, Role.HR)) {
                    addAction("Add Document", true, () -> HrDialogs.documentForm(this, session, directoryService, payrollTalentService));
                    addDangerAction("Delete Document", () -> payrollTalentService.deleteDocument(session, UiTheme.selectedLongId(table)));
                }
            }
            case "Account Requests" -> {
                addSuccessAction("Approve & Link Account",
                        () -> HrDialogs.approveRegistrationDialog(this, session, authService, directoryService, table));
                addDangerAction("Reject Request", () -> {
                    long reqId = UiTheme.selectedLongId(table);
                    String note = JOptionPane.showInputDialog(this, "Reason for rejection:", "");
                    if (note != null) {
                        authService.rejectRegistrationRequest(session, reqId, note);
                    }
                });
            }
            case "Accounts" -> addAction("Create / Link / Reset Account", true,
                    () -> HrDialogs.accountForm(this, session, authService, directoryService));
            case "System Settings" -> {
                if (session.role() == Role.ADMIN) {
                    if ("Ethiopian Tax Brackets".equals(settingsSubView.getSelectedItem())) {
                        addAction("Add Tax Bracket", true,
                                () -> HrDialogs.taxBracketForm(this, session, payrollTalentService, table, false));
                        addAction("Edit Selected Bracket", false,
                                () -> HrDialogs.taxBracketForm(this, session, payrollTalentService, table, true));
                    } else {
                        addAction("Edit Selected Setting", true,
                                () -> HrDialogs.settingForm(this, session, payrollTalentService, table));
                    }
                }
            }
            default -> {
                // No mutation buttons on read-only views.
            }
        }

        if (!"Dashboard".equals(currentView) && !"My Profile".equals(currentView)) {
            JButton exportBtn = UiTheme.secondaryButton("Export Visible CSV");
            exportBtn.addActionListener(e -> exportCsv());
            actionBar.add(exportBtn);

            JButton printReportBtn = UiTheme.secondaryButton("Print / HTML Report");
            printReportBtn.addActionListener(e -> HrDialogs.showHtmlReportDialog(
                    this,
                    "EIS Report — " + currentView,
                    ReportExportService.renderTableReportHtml("Employee Information System — " + currentView, table),
                    currentView.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-") + ".html",
                    920, 620));
            actionBar.add(printReportBtn);
        }
        actionBar.revalidate();
        actionBar.repaint();
    }

    @FunctionalInterface
    private interface UiAction {
        void run() throws Exception;
    }

    private void addAction(String text, boolean primary, UiAction action) {
        JButton btn = primary ? UiTheme.primaryButton(text) : UiTheme.secondaryButton(text);
        wireAction(btn, action);
    }

    private void addSuccessAction(String text, UiAction action) {
        wireAction(UiTheme.successButton(text), action);
    }

    private void addDangerAction(String text, UiAction action) {
        wireAction(UiTheme.dangerButton(text), action);
    }

    private void wireAction(JButton btn, UiAction action) {
        btn.addActionListener(e -> {
            try {
                action.run();
                refreshCurrentView();
            } catch (Exception ex) {
                showError(ex);
            }
        });
        actionBar.add(btn);
    }

    private void exportCsv() {
        try {
            JFileChooser chooser = new JFileChooser();
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            Path path = chooser.getSelectedFile().toPath();
            if (!path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".csv")) {
                path = path.resolveSibling(path.getFileName() + ".csv");
            }
            if (Files.exists(path) && JOptionPane.showConfirmDialog(this,
                    "Replace existing file?", "Confirm Overwrite", JOptionPane.YES_NO_OPTION)
                    != JOptionPane.YES_OPTION) {
                return;
            }
            ReportExportService.exportTableToCsv(table, path);
            JOptionPane.showMessageDialog(this, "Exported to " + path);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void checkSchemaReadiness() {
        try {
            SchemaInspector.SchemaStatus status = SchemaInspector.inspect();
            if (!status.v2Ready()) {
                JOptionPane.showMessageDialog(this,
                        "Some EIS database tables are missing: " + String.join(", ", status.missingTables())
                                + "\nRun: bash database/setup-mysql.sh",
                        "Database Upgrade Required", JOptionPane.WARNING_MESSAGE);
            }
        } catch (Exception ignored) {
            // Surface errors in normal views if connection fails.
        }
    }

    private void showSchemaDetails() {
        try {
            SchemaInspector.SchemaStatus status = SchemaInspector.inspect();
            String msg = status.v2Ready()
                    ? "All EIS v3.0 Blueprint schema tables are present and ready."
                    : "Missing tables: " + String.join(", ", status.missingTables())
                            + "\nRun: bash database/setup-mysql.sh";
            JOptionPane.showMessageDialog(this, msg, "Database Schema Status",
                    status.v2Ready() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void showError(Exception ex) {
        JOptionPane.showMessageDialog(this, ex.getMessage(), "Action Failed", JOptionPane.ERROR_MESSAGE);
    }
}
