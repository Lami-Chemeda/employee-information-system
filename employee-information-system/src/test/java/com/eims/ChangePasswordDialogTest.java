package com.eims;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.eims.security.AccountPasswords;
import org.junit.jupiter.api.Test;

class ChangePasswordDialogTest {
    @Test
    void acceptsValidNewPassword() {
        assertDoesNotThrow(() -> AccountPasswords.validate(
                "old".toCharArray(), "new password".toCharArray(), "new password".toCharArray()));
    }

    @Test
    void rejectsMissingCurrentShortMismatchedAndUnchangedPasswords() {
        assertThrows(IllegalArgumentException.class, () -> AccountPasswords.validate(
                new char[0], "new password".toCharArray(), "new password".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> AccountPasswords.validate(
                "old".toCharArray(), "short".toCharArray(), "short".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> AccountPasswords.validate(
                "old".toCharArray(), "new password".toCharArray(), "other password".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> AccountPasswords.validate(
                "same password".toCharArray(), "same password".toCharArray(), "same password".toCharArray()));
    }
}
