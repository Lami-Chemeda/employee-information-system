package com.eims.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Resolves MySQL connection configuration from environment variables and opens JDBC connections.
 */
public final class DatabaseConfig {
    private static final String DEFAULT_HOST = "localhost";
    private static final String DEFAULT_PORT = "3306";
    private static final String DEFAULT_SCHEMA = "employeeinfo";

    private DatabaseConfig() {
    }

    public static String host() {
        return System.getenv().getOrDefault("EIS_DB_HOST", DEFAULT_HOST);
    }

    public static String port() {
        return System.getenv().getOrDefault("EIS_DB_PORT", DEFAULT_PORT);
    }

    public static String defaultSchema() {
        return System.getenv().getOrDefault("EIS_DB_SCHEMA", DEFAULT_SCHEMA);
    }

    public static String user() throws SQLException {
        String user = System.getenv("EIS_DB_USER");
        if (user == null || user.isBlank()) {
            throw new SQLException("Set the EIS_DB_USER environment variable before starting the application.");
        }
        return user;
    }

    public static String password() {
        return System.getenv().getOrDefault("EIS_DB_PASSWORD", "");
    }

    public static String jdbcUrl(String database) {
        return "jdbc:mysql://" + host() + ":" + port() + "/" + database
                + "?zeroDateTimeBehavior=convertToNull&allowMultiQueries=false";
    }

    public static Connection openConnection() throws SQLException {
        return openConnection(defaultSchema());
    }

    public static Connection openConnection(String database) throws SQLException {
        return DriverManager.getConnection(jdbcUrl(database), user(), password());
    }
}
