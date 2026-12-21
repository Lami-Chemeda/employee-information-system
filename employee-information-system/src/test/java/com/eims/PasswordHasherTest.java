package com.eims;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eims.security.PasswordHasher;
import java.security.GeneralSecurityException;
import org.junit.jupiter.api.Test;

class PasswordHasherTest {
    @Test
    void hashesAndVerifiesPasswords() throws GeneralSecurityException {
        char[] password = "correct horse".toCharArray();
        String firstHash = PasswordHasher.hash(password);
        String secondHash = PasswordHasher.hash(password);

        assertNotEquals(firstHash, secondHash);
        assertTrue(PasswordHasher.verify(password, firstHash));
        assertFalse(PasswordHasher.verify("wrong password".toCharArray(), firstHash));
    }

    @Test
    void acceptsLegacyPasswordsForUpgrade() throws GeneralSecurityException {
        assertTrue(PasswordHasher.verify("chemeda".toCharArray(), "chemeda"));
        assertTrue(PasswordHasher.needsUpgrade("chemeda"));
        assertFalse(PasswordHasher.needsUpgrade(PasswordHasher.hash("chemeda".toCharArray())));
    }
}
