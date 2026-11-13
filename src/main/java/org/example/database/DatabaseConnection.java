package org.example.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String URL =
            "jdbc:postgresql://localhost:5432/streamforge";

    private static final String USER = "postgres";

    public static Connection getConnection() throws SQLException {
        String password = System.getenv("STREAMFORGE_DB_PASSWORD");

        if (password == null || password.isBlank()) {
            throw new SQLException(
                    "STREAMFORGE_DB_PASSWORD is not set. "
                            + "Add it to your Windows user environment variables "
                            + "and restart IntelliJ."
            );
        }

        return DriverManager.getConnection(URL, USER, password);
    }

    public static void main(String[] args) {
        try (Connection connection = getConnection()) {
            System.out.println("StreamForge database connected successfully!");
        } catch (SQLException e) {
            System.out.println("Database connection failed:");
            System.out.println(e.getMessage());
        }
    }
}

