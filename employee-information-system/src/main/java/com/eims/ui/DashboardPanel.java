package com.eims.ui;

import com.eims.model.CoreModels.DashboardMetrics;
import com.eims.model.CoreModels.NotificationItem;
import com.eims.model.CoreModels.Session;
import com.eims.model.Enums.Role;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

/**
 * Role-specific visual HR dashboard with KPI cards, quick actions, chart breakdown, and action inbox.
 */
public final class DashboardPanel extends JPanel {
    private final Session session;
    private final JPanel kpiGrid = new JPanel(new GridLayout(1, 0, 12, 12));
    private final JPanel quickActionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
    private final JLabel chartTitle = new JLabel("Headcount by Department");
    private final DepartmentChartPanel chartPanel = new DepartmentChartPanel();
    private final JPanel notificationsPanel = new JPanel();

    public DashboardPanel(Session session, Consumer<String> onNavigate) {
        this.session = session;
        setLayout(new BorderLayout(14, 14));
        setBackground(UiTheme.BG_SURFACE);
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JPanel topStack = new JPanel(new BorderLayout(0, 12));
        topStack.setOpaque(false);
        kpiGrid.setOpaque(false);
        topStack.add(kpiGrid, BorderLayout.NORTH);

        JPanel quickCard = new JPanel(new BorderLayout(8, 4));
        JLabel quickTitle = new JLabel("Quick Actions");
        quickTitle.setFont(UiTheme.FONT_SUBTITLE);
        quickTitle.setForeground(UiTheme.TEXT_PRIMARY);
        quickCard.add(quickTitle, BorderLayout.NORTH);
        quickActionsPanel.setOpaque(false);
        populateQuickActions(session, onNavigate);
        quickCard.add(quickActionsPanel, BorderLayout.CENTER);
        topStack.add(UiTheme.card(quickCard), BorderLayout.SOUTH);

        add(topStack, BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(1, 2, 16, 16));
        center.setOpaque(false);

        JPanel chartCard = new JPanel(new BorderLayout(8, 8));
        chartTitle.setFont(UiTheme.FONT_SUBTITLE);
        chartTitle.setForeground(UiTheme.TEXT_PRIMARY);
        chartCard.add(chartTitle, BorderLayout.NORTH);
        chartCard.add(chartPanel, BorderLayout.CENTER);
        center.add(UiTheme.card(chartCard));

        JPanel inboxCard = new JPanel(new BorderLayout(8, 8));
        JLabel inboxTitle = new JLabel("Action Inbox & Alerts");
        inboxTitle.setFont(UiTheme.FONT_SUBTITLE);
        inboxTitle.setForeground(UiTheme.TEXT_PRIMARY);
        inboxCard.add(inboxTitle, BorderLayout.NORTH);
        notificationsPanel.setLayout(new BoxLayout(notificationsPanel, BoxLayout.Y_AXIS));
        notificationsPanel.setBackground(Color.WHITE);
        JScrollPane scroll = new JScrollPane(notificationsPanel);
        scroll.setBorder(null);
        inboxCard.add(scroll, BorderLayout.CENTER);
        center.add(UiTheme.card(inboxCard));

        add(center, BorderLayout.CENTER);
    }

    private void populateQuickActions(Session session, Consumer<String> onNavigate) {
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            addQuickButton("Manage Employees", true, () -> onNavigate.accept("Employees"));
            addQuickButton("Departments", false, () -> onNavigate.accept("Departments"));
            addQuickButton("Run Payroll", false, () -> onNavigate.accept("Payroll & Payslips"));
            addQuickButton("Employee Documents", false, () -> onNavigate.accept("Documents"));
        } else if (session.employeeId() != null) {
            addQuickButton("My Profile", true, () -> onNavigate.accept("My Profile"));
        }
        if (session.role() == Role.ADMIN) {
            addQuickButton("Review Account Requests", false, () -> onNavigate.accept("Account Requests"));
            addQuickButton("System Settings", false, () -> onNavigate.accept("System Settings"));
        }
        addQuickButton("Leave & Holidays", false, () -> onNavigate.accept("Leave & Holidays"));
        addQuickButton("Attendance & Shifts", false, () -> onNavigate.accept("Attendance & Shifts"));
        addQuickButton("Notifications & Announcements", false, () -> onNavigate.accept("Notifications & Announcements"));
    }

    private void addQuickButton(String label, boolean primary, Runnable action) {
        JButton btn = primary ? UiTheme.primaryButton(label) : UiTheme.secondaryButton(label);
        btn.addActionListener(e -> action.run());
        quickActionsPanel.add(btn);
    }

    public void updateMetrics(DashboardMetrics m) {
        kpiGrid.removeAll();
        String cur = m.currencySymbol() == null || m.currencySymbol().isBlank() ? "ETB" : m.currencySymbol();
        if (session.hasRole(Role.ADMIN, Role.HR)) {
            chartTitle.setText("Headcount by Department (" + m.scopeLabel() + ")");
            kpiGrid.add(kpiCard("Total Employees", String.valueOf(m.totalEmployees()),
                    m.activeEmployees() + " active · " + m.onLeaveTodayCount() + " on leave", UiTheme.PRIMARY));
            kpiGrid.add(kpiCard("Departments", String.valueOf(m.departmentsCount()),
                    "Active org units", new Color(14, 116, 144)));
            kpiGrid.add(kpiCard("Checked In Today", String.valueOf(m.checkedInTodayCount()),
                    "Logged attendance", UiTheme.SUCCESS));
            kpiGrid.add(kpiCard("Pending Leave", String.valueOf(m.pendingLeaveCount()),
                    "Awaiting decision", UiTheme.WARNING));
            kpiGrid.add(kpiCard("Base Payroll / Mo", cur + " " + m.monthlyPayrollTotal(),
                    m.expiringDocumentsCount() + " expiring docs", new Color(109, 40, 217)));
        } else if (session.role() == Role.MANAGER) {
            chartTitle.setText("Team Breakdown by Employment Status");
            kpiGrid.add(kpiCard("Direct Reports", String.valueOf(m.totalEmployees()),
                    m.onLeaveTodayCount() + " on leave today", UiTheme.PRIMARY));
            kpiGrid.add(kpiCard("Team Checked In", String.valueOf(m.checkedInTodayCount()),
                    "Logged today", UiTheme.SUCCESS));
            kpiGrid.add(kpiCard("Team Pending Leave", String.valueOf(m.pendingLeaveCount()),
                    "Awaiting your approval", UiTheme.WARNING));
            kpiGrid.add(kpiCard("Unread Alerts", String.valueOf(m.unreadNotificationsCount()),
                    "Notifications inbox", new Color(109, 40, 217)));
        } else {
            chartTitle.setText("Remaining Leave Balances (Days)");
            kpiGrid.add(kpiCard("Days Logged (Month)", String.valueOf(m.activeEmployees()),
                    m.checkedInTodayCount() > 0 ? "Checked in today" : "Not checked in today", UiTheme.PRIMARY));
            kpiGrid.add(kpiCard("Pending Leave", String.valueOf(m.pendingLeaveCount()),
                    "In approval workflow", UiTheme.WARNING));
            kpiGrid.add(kpiCard("Latest Net Payslip", cur + " " + m.monthlyPayrollTotal(),
                    "Most recent finalized run", UiTheme.SUCCESS));
            kpiGrid.add(kpiCard("Unread Alerts", String.valueOf(m.unreadNotificationsCount()),
                    m.expiringDocumentsCount() + " expiring docs", new Color(109, 40, 217)));
        }
        kpiGrid.revalidate();
        kpiGrid.repaint();

        chartPanel.setData(m.departmentHeadcount());

        notificationsPanel.removeAll();
        for (NotificationItem item : m.notifications()) {
            notificationsPanel.add(notificationRow(item));
            notificationsPanel.add(Box.createVerticalStrut(8));
        }
        notificationsPanel.revalidate();
        notificationsPanel.repaint();
    }

    private JPanel kpiCard(String label, String value, String sub, Color accent) {
        JPanel inner = new JPanel();
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));

        JLabel titleLbl = new JLabel(label);
        titleLbl.setForeground(UiTheme.TEXT_MUTED);
        titleLbl.setFont(new Font("SansSerif", Font.BOLD, 12));

        JLabel valLbl = new JLabel(value);
        valLbl.setForeground(accent);
        valLbl.setFont(new Font("SansSerif", Font.BOLD, 22));

        JLabel subLbl = new JLabel(sub);
        subLbl.setForeground(UiTheme.TEXT_MUTED);
        subLbl.setFont(new Font("SansSerif", Font.PLAIN, 12));

        inner.add(titleLbl);
        inner.add(Box.createVerticalStrut(4));
        inner.add(valLbl);
        inner.add(Box.createVerticalStrut(4));
        inner.add(subLbl);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(inner, BorderLayout.CENTER);
        UiTheme.card(wrapper);
        return wrapper;
    }

    private JPanel notificationRow(NotificationItem item) {
        JPanel row = new JPanel(new BorderLayout(10, 4));
        row.setBackground(UiTheme.BG_SURFACE);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER_COLOR, 1, true),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

        Color badgeColor = switch (item.severity()) {
            case "ACTION" -> UiTheme.WARNING;
            case "WARN" -> UiTheme.DANGER;
            case "OK" -> UiTheme.SUCCESS;
            default -> UiTheme.PRIMARY;
        };

        JLabel badge = new JLabel(item.severity());
        badge.setForeground(badgeColor);
        badge.setFont(new Font("SansSerif", Font.BOLD, 11));

        JLabel title = new JLabel(item.title());
        title.setFont(UiTheme.FONT_BOLD);
        title.setForeground(UiTheme.TEXT_PRIMARY);

        JLabel detail = new JLabel("<html>" + item.detail() + "</html>");
        detail.setForeground(UiTheme.TEXT_MUTED);
        detail.setFont(new Font("SansSerif", Font.PLAIN, 12));

        JPanel text = new JPanel(new BorderLayout(2, 2));
        text.setOpaque(false);
        text.add(title, BorderLayout.NORTH);
        text.add(detail, BorderLayout.CENTER);

        row.add(badge, BorderLayout.WEST);
        row.add(text, BorderLayout.CENTER);
        return row;
    }

    private static final class DepartmentChartPanel extends JPanel {
        private Map<String, Integer> data = Map.of();

        DepartmentChartPanel() {
            setBackground(Color.WHITE);
        }

        void setData(Map<String, Integer> data) {
            this.data = data == null ? Map.of() : data;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (data.isEmpty()) {
                g2.setColor(UiTheme.TEXT_MUTED);
                g2.drawString("No breakdown data available yet.", 20, 40);
                g2.dispose();
                return;
            }

            int max = Math.max(1, data.values().stream().mapToInt(Integer::intValue).max().orElse(1));
            int y = 20;
            int labelWidth = 155;
            int barAreaWidth = Math.max(80, getWidth() - labelWidth - 70);
            for (Map.Entry<String, Integer> entry : data.entrySet()) {
                if (y > getHeight() - 24) {
                    break;
                }
                g2.setColor(UiTheme.TEXT_PRIMARY);
                g2.setFont(UiTheme.FONT_BODY);
                String name = entry.getKey().length() > 20
                        ? entry.getKey().substring(0, 19) + "…"
                        : entry.getKey();
                g2.drawString(name, 8, y + 16);

                int barWidth = entry.getValue() <= 0
                        ? 4
                        : Math.max(6, (int) Math.round((entry.getValue() * 1.0 / max) * barAreaWidth));
                g2.setColor(UiTheme.PRIMARY);
                g2.fillRoundRect(labelWidth, y + 2, barWidth, 20, 6, 6);

                g2.setColor(UiTheme.TEXT_PRIMARY);
                g2.setFont(UiTheme.FONT_BOLD);
                g2.drawString(String.valueOf(entry.getValue()), labelWidth + barWidth + 8, y + 17);
                y += 34;
            }
            g2.dispose();
        }
    }
}
