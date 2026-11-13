package com.streamforge.backend.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class BackendAuthService {

    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder;

    public BackendAuthService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    public Optional<AuthenticatedUser> authenticate(
            String email,
            String password
    ) {
        if (email == null || email.isBlank()
                || password == null || password.isBlank()) {
            return Optional.empty();
        }

        String sql = """
                SELECT id, username, email, password_hash
                FROM users
                WHERE email = ?
                """;

        List<AuthenticatedUser> users = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> {
                    String storedHash = rs.getString("password_hash");

                    if (!passwordEncoder.matches(password, storedHash)) {
                        return null;
                    }

                    return new AuthenticatedUser(
                            rs.getLong("id"),
                            rs.getString("username"),
                            rs.getString("email")
                    );
                },
                email.trim()
        );

        return users.stream()
                .filter(user -> user != null)
                .findFirst();
    }

    public record AuthenticatedUser(
            long id,
            String username,
            String email
    ) {}
}

