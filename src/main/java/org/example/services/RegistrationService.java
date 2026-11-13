
package org.example.services;

import org.example.authentication.PasswordService;
import org.example.database.DatabaseConnection;
import org.example.models.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class RegistrationService {

    public User registerUser(String username, String email, String password)
            throws SQLException {

        // Validate input
        if (username == null || username.isBlank()
                || email == null || email.isBlank()
                || password == null || password.isBlank()) {
            throw new IllegalArgumentException(
                    "All registration fields are required."
            );
        }

        if (password.length() < 8) {
            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters."
            );
        }

        // Hash password before saving it
        String passwordHash = PasswordService.hashPassword(password);

        String sql = """
                INSERT INTO users (username, email, password_hash)
                VALUES (?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, username.trim());
            statement.setString(2, email.trim().toLowerCase());
            statement.setString(3, passwordHash);

            statement.executeUpdate();

            try (ResultSet result = statement.getGeneratedKeys()) {
                if (result.next()) {
                    int id = result.getInt(1);

                    return new User(
                            id,
                            username.trim(),
                            email.trim().toLowerCase(),
                            passwordHash
                    );
                }
            }
        }

        throw new SQLException("Account registration failed.");
    }
}

