
package org.example.services;

import org.example.authentication.PasswordService;
import org.example.database.DatabaseConnection;
import org.example.models.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class LoginService {

    public Optional<User> loginUser(String email, String password)
            throws SQLException {

        // Validate input
        if (email == null || email.isBlank()
                || password == null || password.isBlank()) {
            return Optional.empty();
        }

        String sql = """
                SELECT id, username, email, password_hash
                FROM users
                WHERE email = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email.trim().toLowerCase());

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    String storedHash = result.getString("password_hash");

                    // Verify entered password against stored BCrypt hash
                    if (PasswordService.verifyPassword(password, storedHash)) {

                        User user = new User(
                                result.getInt("id"),
                                result.getString("username"),
                                result.getString("email"),
                                storedHash
                        );

                        return Optional.of(user);
                    }
                }
            }
        }

        // Incorrect email or password
        return Optional.empty();
    }
}
