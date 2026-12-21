package com.eims.security;

import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;

/**
 * Password policy validation and optimistic-concurrency password updates.
 */
public final class AccountPasswords {
    private AccountPasswords() {
    }

    public static void validate(char[] current, char[] replacement, char[] confirmation) {
        if (current.length == 0) {
            throw new IllegalArgumentException("Enter your current password.");
        }
        if (replacement.length < 8 || replacement.length > 255) {
            throw new IllegalArgumentException("New password must contain 8 to 255 characters.");
        }
        if (!Arrays.equals(replacement, confirmation)) {
            throw new IllegalArgumentException("The new passwords do not match.");
        }
        if (Arrays.equals(current, replacement)) {
            throw new IllegalArgumentException("The new password must be different from the current password.");
        }
    }

    public static void change(Connection connection, String username, char[] current, char[] replacement)
            throws SQLException, GeneralSecurityException {
        String stored;
        try (PreparedStatement lookup = connection.prepareStatement(
                "SELECT password FROM employees.login WHERE username = ?")) {
            lookup.setString(1, username);
            try (ResultSet result = lookup.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalArgumentException("Account no longer exists.");
                }
                stored = result.getString(1);
            }
        }
        if (!PasswordHasher.verify(current, stored)) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE employees.login SET password = ? WHERE username = ? AND BINARY password = BINARY ?")) {
            update.setString(1, PasswordHasher.hash(replacement));
            update.setString(2, username);
            update.setString(3, stored);
            if (update.executeUpdate() != 1) {
                throw new IllegalArgumentException(
                        "The account changed while you were updating it. Please try again.");
            }
        }
    }
}
