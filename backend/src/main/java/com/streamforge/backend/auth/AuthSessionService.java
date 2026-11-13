package com.streamforge.backend.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Base64;

@Service
public class AuthSessionService {

    private static final long SESSION_DURATION_HOURS = 24;

    private final JdbcTemplate jdbcTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthSessionService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Creates a secure session for an authenticated StreamForge user.
     * The raw token is returned once; only its SHA-256 hash is stored.
     */
    public SessionToken createSession(long userId) {

        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        String tokenHash = hashToken(rawToken);

        Instant expiresAt = Instant.now()
                .plusSeconds(SESSION_DURATION_HOURS * 60 * 60);

        jdbcTemplate.update("""
                DELETE FROM user_sessions
                WHERE expires_at <= CURRENT_TIMESTAMP
                """);

        jdbcTemplate.update("""
                INSERT INTO user_sessions (user_id, token_hash, expires_at)
                VALUES (?, ?, ?)
                """,
                userId,
                tokenHash,
                java.sql.Timestamp.from(expiresAt)
        );

        return new SessionToken(rawToken, expiresAt);
    }

    /**
     * Verifies a session token and returns its StreamForge user ID.
     */
    public Optional<Long> getUserIdFromToken(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }

        String tokenHash = hashToken(rawToken);

        List<Long> userIds = jdbcTemplate.query(
                """
                SELECT user_id
                FROM user_sessions
                WHERE token_hash = ?
                  AND expires_at > CURRENT_TIMESTAMP
                """,
                (rs, rowNum) -> rs.getLong("user_id"),
                tokenHash
        );

        return userIds.stream().findFirst();
    }

    /**
     * Revokes a session when the user signs out.
     */
    public void revokeSession(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        String tokenHash = hashToken(rawToken);

        jdbcTemplate.update("""
                DELETE FROM user_sessions
                WHERE token_hash = ?
                """,
                tokenHash
        );
    }

    private String hashToken(String token) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(
                    "SHA-256 is unavailable.", e
            );
        }
    }

    public record SessionToken(
            String token,
            Instant expiresAt
    ) {}
}

