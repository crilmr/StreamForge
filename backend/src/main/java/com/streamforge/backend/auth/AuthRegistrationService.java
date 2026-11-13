package com.streamforge.backend.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthRegistrationService {

    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder;

    public AuthRegistrationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    public RegisteredUser register(
            String username,
            String email,
            String password
    ) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required.");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required.");
        }

        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException(
                    "Password must be at least 8 characters."
            );
        }

        username = username.trim();
        email = email.trim().toLowerCase();

        if (username.length() > 50) {
            throw new IllegalArgumentException(
                    "Username cannot exceed 50 characters."
            );
        }

        if (email.length() > 255 || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }

        Integer existing = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM users
                WHERE LOWER(username) = LOWER(?)
                   OR LOWER(email) = LOWER(?)
                """,
                Integer.class,
                username,
                email
        );

        if (existing != null && existing > 0) {
            throw new IllegalArgumentException(
                    "That username or email is already registered."
            );
        }

        String passwordHash = passwordEncoder.encode(password);

        Long userId = jdbcTemplate.queryForObject(
                """
                INSERT INTO users (username, email, password_hash)
                VALUES (?, ?, ?)
                RETURNING id
                """,
                Long.class,
                username,
                email,
                passwordHash
        );

        return new RegisteredUser(userId, username, email);
    }

    public record RegisteredUser(
            long id,
            String username,
            String email
    ) {}
}

