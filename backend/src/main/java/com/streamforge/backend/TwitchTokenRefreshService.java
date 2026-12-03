package com.streamforge.backend;

import com.streamforge.backend.services.TokenEncryptionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class TwitchTokenRefreshService {

    private static final long REFRESH_BEFORE_EXPIRATION_SECONDS = 300;

    private final JdbcTemplate jdbcTemplate;
    private final TokenEncryptionService encryptionService;
    private final RestClient restClient = RestClient.create();

    @Value("${twitch.client-id}")
    private String clientId;

    @Value("${twitch.client-secret}")
    private String clientSecret;

    @Value("${twitch.auth-url}")
    private String authUrl;

    public TwitchTokenRefreshService(
            JdbcTemplate jdbcTemplate,
            TokenEncryptionService encryptionService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.encryptionService = encryptionService;
    }

    /**
     * Returns a valid Twitch access token for a StreamForge user.
     * Refreshes the token if it is expired or close to expiration.
     */
    public synchronized String getValidAccessToken(long streamForgeUserId) {

        List<StoredTokens> accounts = jdbcTemplate.query(
                """
                SELECT access_token_encrypted,
                       refresh_token_encrypted,
                       token_expires_at
                FROM twitch_accounts
                WHERE user_id = ?
                """,
                (rs, rowNum) -> new StoredTokens(
                        rs.getString("access_token_encrypted"),
                        rs.getString("refresh_token_encrypted"),
                        rs.getTimestamp("token_expires_at")
                ),
                streamForgeUserId
        );

        if (accounts.isEmpty()) {
            throw new IllegalStateException(
                    "No Twitch account is connected to this StreamForge user."
            );
        }

        StoredTokens stored = accounts.get(0);

        if (stored.refreshTokenEncrypted() == null
                || stored.refreshTokenEncrypted().isBlank()) {
            throw new IllegalStateException(
                    "The Twitch refresh token is missing. Reconnect Twitch."
            );
        }

        Instant expiration = stored.tokenExpiresAt() == null
                ? Instant.EPOCH
                : stored.tokenExpiresAt().toInstant();

        Instant refreshThreshold = Instant.now()
                .plusSeconds(REFRESH_BEFORE_EXPIRATION_SECONDS);

        if (expiration.isAfter(refreshThreshold)) {
            return encryptionService.decrypt(
                    stored.accessTokenEncrypted()
            );
        }

        return refreshTokens(streamForgeUserId, stored);
    }

    private String refreshTokens(
            long streamForgeUserId,
            StoredTokens stored
    ) {
        String refreshToken = encryptionService.decrypt(
                stored.refreshTokenEncrypted()
        );

        MultiValueMap<String, String> form =
                new LinkedMultiValueMap<>();

        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);

        Map<?, ?> response = restClient.post()
                .uri(authUrl + "/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);

        if (response == null
                || response.get("access_token") == null
                || response.get("refresh_token") == null
                || !(response.get("expires_in") instanceof Number expiresIn)) {

            throw new IllegalStateException(
                    "Twitch did not return valid refreshed tokens."
            );
        }

        String newAccessToken =
                response.get("access_token").toString();

        String newRefreshToken =
                response.get("refresh_token").toString();

        long expiresInSeconds = expiresIn.longValue();

        if (newAccessToken.isBlank()
                || newRefreshToken.isBlank()
                || expiresInSeconds <= 0) {
            throw new IllegalStateException(
                    "Twitch returned incomplete refreshed tokens."
            );
        }

        Instant newExpiration = Instant.now()
                .plusSeconds(expiresInSeconds);

        String encryptedAccessToken =
                encryptionService.encrypt(newAccessToken);

        String encryptedRefreshToken =
                encryptionService.encrypt(newRefreshToken);

        int updated = jdbcTemplate.update(
                """
                UPDATE twitch_accounts
                SET access_token_encrypted = ?,
                    refresh_token_encrypted = ?,
                    token_expires_at = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE user_id = ?
                """,
                encryptedAccessToken,
                encryptedRefreshToken,
                Timestamp.from(newExpiration),
                streamForgeUserId
        );

        if (updated != 1) {
            throw new IllegalStateException(
                    "Could not save the refreshed Twitch tokens."
            );
        }

        return newAccessToken;
    }

    private record StoredTokens(
            String accessTokenEncrypted,
            String refreshTokenEncrypted,
            Timestamp tokenExpiresAt
    ) {}
}

