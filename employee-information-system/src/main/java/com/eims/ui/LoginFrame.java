package com.eims.ui;

import com.eims.model.CoreModels.Session;
import com.eims.service.AuthService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Modern sign-in window with high-contrast styling and employee self-registration.
 */
public final class LoginFrame extends JFrame {
    private final AuthService authService = new AuthService();
    private final JTextField usernameField = new JTextField(22);
    private final JPasswordField passwordField = new JPasswordField(22);
    private final JCheckBox showPassword = new JCheckBox("Show password");

    public LoginFrame() {
        super("Employee Information System — Sign In");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(880, 510));
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.add(buildBrandPanel(), BorderLayout.WEST);
        root.add(buildFormPanel(), BorderLayout.CENTER);
        setContentPane(root);

        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildBrandPanel() {
        JPanel panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setPaint(new GradientPaint(
                        0, 0, new Color(15, 23, 42),
                        getWidth(), getHeight(), new Color(30, 58, 138)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        panel.setPreferredSize(new Dimension(330, 510));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(38, 30, 30, 30));

        JLabel badge = new JLabel("  EIS v2.0  ");
        badge.setOpaque(true);
        badge.setBackground(new Color(37, 99, 235));
        badge.setForeground(Color.WHITE);
        badge.setFont(new Font("SansSerif", Font.BOLD, 12));
        badge.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        badge.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel("<html>Employee<br>Information<br>System</html>");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 30));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel tagline = new JLabel("Complete HR & Workforce Platform");
        tagline.setForeground(new Color(147, 197, 253));
        tagline.setFont(new Font("SansSerif", Font.BOLD, 13));
        tagline.setAlignmentX(Component.LEFT_ALIGNMENT);

        panel.add(badge);
        panel.add(Box.createVerticalStrut(16));
        panel.add(title);
        panel.add(Box.createVerticalStrut(10));
        panel.add(tagline);
        panel.add(Box.createVerticalStrut(24));

        String[] highlights = {
                "Employee Directory & HR Profiles",
                "Departments, Budgets & Org Heads",
                "Leave Balances & Approvals",
                "Attendance Shifts & Payroll",
                "Reviews, Documents & Audit Log"
        };
        for (String item : highlights) {
            JLabel row = new JLabel("✓  " + item);
            row.setForeground(new Color(226, 232, 240));
            row.setFont(new Font("SansSerif", Font.PLAIN, 13));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(row);
            panel.add(Box.createVerticalStrut(9));
        }

        panel.add(Box.createVerticalGlue());

        JLabel footer = new JLabel("Verified Role-Based Access Control");
        footer.setForeground(new Color(148, 163, 184));
        footer.setFont(UiTheme.FONT_SMALL);
        footer.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(footer);
        return panel;
    }

    private JPanel buildFormPanel() {
        JPanel container = new JPanel(new GridBagLayout());
        container.setBackground(Color.WHITE);
        container.setBorder(BorderFactory.createEmptyBorder(36, 44, 36, 44));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;

        JLabel heading = new JLabel("Welcome back");
        heading.setFont(UiTheme.FONT_HERO);
        heading.setForeground(UiTheme.TEXT_PRIMARY);
        container.add(heading, gbc);

        gbc.gridy++;
        JLabel hint = new JLabel("Sign in with your approved account, or create a new employee account.");
        hint.setForeground(UiTheme.TEXT_MUTED);
        hint.setFont(UiTheme.FONT_BODY);
        container.add(hint, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(22, 4, 4, 4);
        JLabel userLbl = new JLabel("Username");
        userLbl.setFont(UiTheme.FONT_BOLD);
        userLbl.setForeground(UiTheme.TEXT_PRIMARY);
        container.add(userLbl, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(2, 4, 10, 4);
        UiTheme.styleField(usernameField);
        usernameField.setPreferredSize(new Dimension(360, 40));
        container.add(usernameField, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(8, 4, 4, 4);
        JLabel passLbl = new JLabel("Password");
        passLbl.setFont(UiTheme.FONT_BOLD);
        passLbl.setForeground(UiTheme.TEXT_PRIMARY);
        container.add(passLbl, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(2, 4, 6, 4);
        UiTheme.styleField(passwordField);
        passwordField.setPreferredSize(new Dimension(360, 40));
        char defaultEcho = passwordField.getEchoChar();
        showPassword.setBackground(Color.WHITE);
        showPassword.setForeground(UiTheme.TEXT_SECONDARY);
        showPassword.setFont(UiTheme.FONT_BODY);
        showPassword.addActionListener(e ->
                passwordField.setEchoChar(showPassword.isSelected() ? (char) 0 : defaultEcho));
        container.add(passwordField, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(2, 2, 12, 4);
        container.add(showPassword, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(10, 4, 4, 4);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        buttons.setBackground(Color.WHITE);

        JButton loginBtn = UiTheme.primaryButton("Sign in");
        loginBtn.setPreferredSize(new Dimension(115, 40));
        loginBtn.addActionListener(e -> signIn());

        JButton createAccountBtn = UiTheme.accentOutlineButton("Create account");
        createAccountBtn.setPreferredSize(new Dimension(150, 40));
        createAccountBtn.addActionListener(e -> new CreateAccountDialog(this, authService).setVisible(true));

        JButton clearBtn = UiTheme.secondaryButton("Clear");
        clearBtn.setPreferredSize(new Dimension(88, 40));
        clearBtn.addActionListener(e -> {
            usernameField.setText("");
            passwordField.setText("");
            usernameField.requestFocusInWindow();
        });

        buttons.add(loginBtn);
        buttons.add(createAccountBtn);
        buttons.add(clearBtn);
        container.add(buttons, gbc);

        getRootPane().setDefaultButton(loginBtn);
        return container;
    }

    private void signIn() {
        String username = usernameField.getText().trim();
        char[] password = passwordField.getPassword();
        if (username.isEmpty() || password.length == 0) {
            JOptionPane.showMessageDialog(this, "Enter both username and password.",
                    "Sign In", JOptionPane.WARNING_MESSAGE);
            Arrays.fill(password, '\0');
            return;
        }
        try {
            Session session = authService.authenticate(username, password);
            if (session.mustChangePassword()) {
                JOptionPane.showMessageDialog(this,
                        "You must change your temporary password before continuing.");
                ChangePasswordDialog dialog = new ChangePasswordDialog(this, session, authService);
                dialog.setVisible(true);
                if (!dialog.wasChanged()) {
                    passwordField.setText("");
                    return;
                }
            }
            MainFrame mainFrame = new MainFrame(session);
            dispose();
            mainFrame.setVisible(true);
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Sign In Failed", JOptionPane.ERROR_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not sign in: " + ex.getMessage(),
                    "Database / Sign In Error", JOptionPane.ERROR_MESSAGE);
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
