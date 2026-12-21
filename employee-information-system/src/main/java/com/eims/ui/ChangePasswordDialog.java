package com.eims.ui;

import com.eims.model.CoreModels.Session;
import com.eims.security.AccountPasswords;
import com.eims.service.AuthService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;

/**
 * Modal dialog for changing the active user's password.
 */
public final class ChangePasswordDialog extends JDialog {
    private final Session session;
    private final AuthService authService;
    private boolean changed;
    private final JPasswordField current = new JPasswordField(20);
    private final JPasswordField replacement = new JPasswordField(20);
    private final JPasswordField confirmation = new JPasswordField(20);

    public ChangePasswordDialog(JFrame owner, Session session, AuthService authService) {
        super(owner, "Change Password", true);
        this.session = session;
        this.authService = authService;

        JPanel fields = new JPanel(new GridLayout(0, 2, 12, 12));
        fields.setBackground(java.awt.Color.WHITE);
        fields.setBorder(BorderFactory.createEmptyBorder(18, 18, 14, 18));
        UiTheme.styleField(current);
        UiTheme.styleField(replacement);
        UiTheme.styleField(confirmation);
        fields.add(new JLabel("Current password:"));
        fields.add(current);
        fields.add(new JLabel("New password (8+ chars):"));
        fields.add(replacement);
        fields.add(new JLabel("Confirm new password:"));
        fields.add(confirmation);

        JButton save = UiTheme.primaryButton("Change password");
        JButton cancel = UiTheme.secondaryButton("Cancel");
        save.addActionListener(event -> submit());
        cancel.addActionListener(event -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 12, 12, 12));
        buttons.add(cancel);
        buttons.add(save);

        add(fields, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(save);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        pack();
        setLocationRelativeTo(owner);
    }

    private void submit() {
        char[] oldPassword = current.getPassword();
        char[] newPassword = replacement.getPassword();
        char[] confirmPassword = confirmation.getPassword();
        try {
            AccountPasswords.validate(oldPassword, newPassword, confirmPassword);
            authService.changePassword(session, oldPassword, newPassword);
            changed = true;
            JOptionPane.showMessageDialog(this, "Password changed successfully.");
            dispose();
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Check Password", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not change password: " + ex.getMessage(),
                    "Password Change Failed", JOptionPane.ERROR_MESSAGE);
        } finally {
            Arrays.fill(oldPassword, '\0');
            Arrays.fill(newPassword, '\0');
            Arrays.fill(confirmPassword, '\0');
            current.setText("");
            replacement.setText("");
            confirmation.setText("");
        }
    }

    public boolean wasChanged() {
        return changed;
    }
}
