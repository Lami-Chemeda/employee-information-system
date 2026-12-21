package com.eims;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.eims.security.AccountPasswords;
import com.eims.security.PasswordHasher;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

class AccountPasswordsMySqlTest {
    @Test
    void checksCurrentPasswordAndStoresANewHash() throws Exception {
        String url = System.getenv("EIS_TEST_MYSQL_URL");
        assumeTrue(url != null && !url.isBlank(), "Set EIS_TEST_MYSQL_URL for MySQL integration tests");
        try (Connection connection = DriverManager.getConnection(url,
                System.getenv("EIS_TEST_MYSQL_USER"), System.getenv("EIS_TEST_MYSQL_PASSWORD"));
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TEMPORARY TABLE login (username VARCHAR(23) PRIMARY KEY, password VARCHAR(255) NOT NULL)");
            statement.executeUpdate("INSERT INTO login VALUES ('test-user', 'old-password')");

            assertThrows(IllegalArgumentException.class, () -> AccountPasswords.change(
                    connection, "test-user", "wrong".toCharArray(), "new-password".toCharArray()));
            AccountPasswords.change(connection, "test-user", "old-password".toCharArray(), "new-password".toCharArray());

            try (ResultSet result = statement.executeQuery("SELECT password FROM login WHERE username = 'test-user'")) {
                assertTrue(result.next());
                String stored = result.getString(1);
                assertTrue(PasswordHasher.verify("new-password".toCharArray(), stored));
                assertFalse(PasswordHasher.verify("old-password".toCharArray(), stored));
                assertFalse(PasswordHasher.needsUpgrade(stored));
            }
        }
    }
}
