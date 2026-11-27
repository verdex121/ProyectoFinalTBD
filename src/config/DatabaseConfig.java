package config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConfig {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/biblioteca?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true";
    private static final String URL = System.getenv().getOrDefault("BIBLIOTECA_DB_URL", DEFAULT_URL);
    private static final String USER = System.getenv().getOrDefault("BIBLIOTECA_DB_USER", "biblioteca_app");
    private static final String PASSWORD = System.getenv().getOrDefault("BIBLIOTECA_DB_PASSWORD", "biblioteca123");

    private DatabaseConfig() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public static String getApplicationUser() {
        return USER;
    }
}