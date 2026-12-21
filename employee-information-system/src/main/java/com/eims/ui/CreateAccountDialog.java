package com.eims.ui;

import com.eims.model.Enums.Role;
import com.eims.service.AuthService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Self-service employee account registration dialog requiring administrator approval before sign-in.
 */
public final class CreateAccountDialog extends JDialog {
    private final AuthService authService;
    private final JTextField fullNameField = new JTextField(22);
    private final JTextField employeeCodeField = new JTextField(22);
    private final JTextField emailField = new JTextField(22);
    private final JTextField phoneField = new JTextField(22);
    private final JComboBox<Role> roleBox = new JComboBox<>(new Role[]{Role.STAFF, Role.MANAGER, Role.HR});
    private final JTextField usernameField = new JTextField(22);
    private final JPasswordField passwordField = new JPasswordField(22);
    private final JPasswordField confirmField = new JPasswordField(22);

    public CreateAccountDialog(JFrame owner, AuthService authService) {
        super(owner, "Create Employee Account", true);
        this.authService = authService;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Color.WHITE);
        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildForm(), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);
        setContentPane(root);

        pack();
        setLocationRelativeTo(owner);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel();
        header.setBackground(UiTheme.SIDEBAR_BG);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        JLabel title = new JLabel("Employee Account Registration");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 17));

        JLabel note = new JLabel("An administrator must verify and approve your request before you can sign in.");
        note.setForeground(new Color(203, 213, 225));
        note.setFont(new Font("SansSerif", Font.PLAIN, 12));

        header.add(title);
        header.add(note);
        return header;
    }

    private JPanel buildForm() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(16, 22, 10, 22));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        addRow(panel, gbc, 0, "Full Name *", fullNameField);
        addRow(panel, gbc, 1, "Employee Code (optional)", employeeCodeField);
        addRow(panel, gbc, 2, "Work Email *", emailField);
        addRow(panel, gbc, 3, "Phone *", phoneField);
        addRow(panel, gbc, 4, "Requested Role *", roleBox);
        addRow(panel, gbc, 5, "Username *", usernameField);
        addRow(panel, gbc, 6, "Password (8+ chars) *", passwordField);
        addRow(panel, gbc, 7, "Confirm Password *", confirmField);

        return panel;
    }

    private static void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component comp) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0.0;
        JLabel lbl = new JLabel(label);
        lbl.setFont(UiTheme.FONT_BOLD);
        lbl.setForeground(UiTheme.TEXT_PRIMARY);
        panel.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        if (comp instanceof JTextField tf) {
            UiTheme.styleField(tf);
        }
        comp.setPreferredSize(new Dimension(260, 34));
        panel.add(comp, gbc);
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        footer.setBackground(UiTheme.BG_SURFACE);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.BORDER_COLOR));

        JButton cancelBtn = UiTheme.secondaryButton("Cancel");
        cancelBtn.addActionListener(e -> dispose());

        JButton submitBtn = UiTheme.primaryButton("Submit Request");
        submitBtn.addActionListener(e -> submit());

        footer.add(cancelBtn);
        footer.add(submitBtn);
        getRootPane().setDefaultButton(submitBtn);
        return footer;
    }

    private void submit() {
        char[] password = passwordField.getPassword();
        char[] confirmation = confirmField.getPassword();
        try {
            authService.registerEmployeeAccount(
                    usernameField.getText(),
                    employeeCodeField.getText(),
                    fullNameField.getText(),
                    emailField.getText(),
                    phoneField.getText(),
                    (Role) roleBox.getSelectedItem(),
                    password,
                    confirmation);
            JOptionPane.showMessageDialog(this,
                    "Registration submitted! An administrator will verify and approve your account before you can sign in.",
                    "Request Submitted",
                    JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Check Details", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not submit registration: " + ex.getMessage(),
                    "Registration Error", JOptionPane.ERROR_MESSAGE);
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(confirmation, '\0');
            passwordField.setText("");
            confirmField.setText("");
        }
    }
}
