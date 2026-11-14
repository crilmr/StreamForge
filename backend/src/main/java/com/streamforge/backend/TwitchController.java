
package com.streamforge.backend;

import com.streamforge.backend.auth.AuthSessionService;
import com.streamforge.backend.services.TokenEncryptionService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@RestController
public class TwitchController {

    private static final long OAUTH_STATE_LIFETIME_SECONDS = 600;

    @Value("${twitch.client-id}")
    private String clientId;

    @Value("${twitch.client-secret}")
    private String clientSecret;

    @Value("${twitch.redirect-uri}")
    private String redirectUri;

    @Value("${twitch.auth-url}")
    private String authUrl;

    @Value("${twitch.api-url}")
    private String apiUrl;

    private final RestClient restClient;
    private final JdbcTemplate jdbcTemplate;
    private final AuthSessionService sessionService;
    private final TokenEncryptionService encryptionService;
    private final SecureRandom secureRandom = new SecureRandom();

    public TwitchController(
            JdbcTemplate jdbcTemplate,
            AuthSessionService sessionService,
            TokenEncryptionService encryptionService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.sessionService = sessionService;
        this.encryptionService = encryptionService;
        this.restClient = RestClient.create();
    }

    // ---------------------------------------------------------
    // START TWITCH CONNECTION
    // ---------------------------------------------------------

    @GetMapping("/api/twitch/connect")
    public ResponseEntity<?> connectTwitch(
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {
        String sessionToken = extractToken(authorization);

        if (sessionToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Missing StreamForge session token.");
        }

        var userId = sessionService.getUserIdFromToken(sessionToken);

        if (userId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Your StreamForge session is invalid or expired.");
        }

        try {
            // Remove old, expired OAuth states.
            jdbcTemplate.update("""
                    DELETE FROM twitch_oauth_states
                    WHERE expires_at <= CURRENT_TIMESTAMP
                    """);

            // Generate a secure, unpredictable, one-time state.
            byte[] randomBytes = new byte[32];
            secureRandom.nextBytes(randomBytes);

            String state = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(randomBytes);

            Instant expiresAt = Instant.now()
                    .plusSeconds(OAUTH_STATE_LIFETIME_SECONDS);

            // Associate this OAuth attempt with the logged-in user.
            jdbcTemplate.update("""
                    INSERT INTO twitch_oauth_states
                        (state, user_id, expires_at)
                    VALUES (?, ?, ?)
                    """,
                    state,
                    userId.get(),
                    Timestamp.from(expiresAt)
            );

            String authorizationUrl = UriComponentsBuilder
                    .fromUriString(authUrl + "/authorize")
                    .queryParam("client_id", clientId)
                    .queryParam("redirect_uri", redirectUri)
                    .queryParam("response_type", "code")
                    .queryParam("scope", "")
                    .queryParam("state", state)
                    .build()
                    .encode()
                    .toUriString();

            return ResponseEntity.status(HttpStatus.FOUND)
                    .header("Location", authorizationUrl)
                    .build();

        } catch (Exception exception) {
            System.err.println(
                    "Could not start Twitch authorization: "
                            + exception.getClass().getSimpleName()
            );

            return ResponseEntity.internalServerError()
                    .body("Unable to start Twitch authorization.");
        }
    }

    // ---------------------------------------------------------
    // TWITCH OAUTH CALLBACK
    // ---------------------------------------------------------

    @GetMapping("/api/twitch/callback")
    public ResponseEntity<String> twitchCallback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error
    ) {
        if (error != null) {
            if (state != null) {
                deleteOAuthState(state);
            }

            return ResponseEntity.badRequest()
                    .body("Twitch authorization was declined. Return to StreamForge and try again.");
        }

        if (code == null || code.isBlank()
                || state == null || state.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Missing Twitch authorization information.");
        }

        // Atomically consume the state. It can only be used once.
        List<Long> matchingUsers = jdbcTemplate.query(
                """
                DELETE FROM twitch_oauth_states
                WHERE state = ?
                  AND expires_at > CURRENT_TIMESTAMP
                RETURNING user_id
                """,
                (resultSet, rowNumber) -> resultSet.getLong("user_id"),
                state
        );

        if (matchingUsers.isEmpty()) {
            // Remove the state if it existed but had expired.
            deleteOAuthState(state);

            return ResponseEntity.badRequest()
                    .body("Your Twitch authorization request is invalid or expired. Return to StreamForge and try again.");
        }

        long streamForgeUserId = matchingUsers.get(0);

        try {
            // Exchange the authorization code for Twitch tokens.
            MultiValueMap<String, String> form =
                    new LinkedMultiValueMap<>();

            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);
            form.add("code", code);
            form.add("grant_type", "authorization_code");
            form.add("redirect_uri", redirectUri);

            Map<?, ?> tokenResponse = restClient.post()
                    .uri(authUrl + "/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);

            if (tokenResponse == null
                    || tokenResponse.get("access_token") == null
                    || tokenResponse.get("refresh_token") == null
                    || tokenResponse.get("expires_in") == null) {

                return ResponseEntity.internalServerError()
                        .body("Twitch did not return all required authorization tokens.");
            }

            String accessToken =
                    tokenResponse.get("access_token").toString();

            String refreshToken =
                    tokenResponse.get("refresh_token").toString();

            long expiresIn = Long.parseLong(
                    tokenResponse.get("expires_in").toString()
            );

            if (expiresIn <= 0) {
                return ResponseEntity.internalServerError()
                        .body("Twitch returned an invalid token expiration.");
            }

            Instant tokenExpiresAt = Instant.now()
                    .plusSeconds(expiresIn);

            // Retrieve the authenticated Twitch user's profile.
            Map<?, ?> userResponse = restClient.get()
                    .uri(apiUrl + "/users")
                    .header("Client-Id", clientId)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(Map.class);

            if (userResponse == null
                    || !(userResponse.get("data") instanceof List<?> users)
                    || users.isEmpty()) {

                return ResponseEntity.internalServerError()
                        .body("Could not retrieve your Twitch profile.");
            }

            Map<?, ?> twitchUser = (Map<?, ?>) users.get(0);

            if (twitchUser.get("id") == null
                    || twitchUser.get("login") == null) {
                return ResponseEntity.internalServerError()
                        .body("Twitch returned an incomplete user profile.");
            }

            String twitchUserId = twitchUser.get("id").toString();
            String twitchUsername = twitchUser.get("login").toString();

            String twitchDisplayName = twitchUser.get("display_name") == null
                    ? twitchUsername
                    : twitchUser.get("display_name").toString();

            // Encrypt tokens before they are stored in PostgreSQL.
            String encryptedAccessToken =
                    encryptionService.encrypt(accessToken);

            String encryptedRefreshToken =
                    encryptionService.encrypt(refreshToken);

            String scopes = "";

            if (tokenResponse.get("scope") instanceof List<?> scopeList) {
                scopes = scopeList.stream()
                        .map(Object::toString)
                        .reduce((first, second) -> first + " " + second)
                        .orElse("");
            }

            // Save the Twitch account for the authenticated StreamForge user.
            // Reconnecting updates that user's existing Twitch connection.
            jdbcTemplate.update("""
                    INSERT INTO twitch_accounts (
                        user_id,
                        twitch_user_id,
                        twitch_username,
                        twitch_display_name,
                        access_token_encrypted,
                        refresh_token_encrypted,
                        token_expires_at,
                        scopes,
                        updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                    ON CONFLICT (user_id)
                    DO UPDATE SET
                        twitch_user_id = EXCLUDED.twitch_user_id,
                        twitch_username = EXCLUDED.twitch_username,
                        twitch_display_name = EXCLUDED.twitch_display_name,
                        access_token_encrypted = EXCLUDED.access_token_encrypted,
                        refresh_token_encrypted = EXCLUDED.refresh_token_encrypted,
                        token_expires_at = EXCLUDED.token_expires_at,
                        scopes = EXCLUDED.scopes,
                        updated_at = CURRENT_TIMESTAMP
                    """,
                    streamForgeUserId,
                    twitchUserId,
                    twitchUsername,
                    twitchDisplayName,
                    encryptedAccessToken,
                    encryptedRefreshToken,
                    Timestamp.from(tokenExpiresAt),
                    scopes
            );

            // Never return or log either Twitch token.
            return ResponseEntity.ok(
                    "Twitch successfully connected to your StreamForge account! Welcome, "
                            + twitchDisplayName + " (@" + twitchUsername + "). You can return to StreamForge."
            );

        } catch (DataIntegrityViolationException exception) {
            System.err.println(
                    "Twitch account linking conflict: "
                            + exception.getClass().getSimpleName()
            );

            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("This Twitch account is already linked to another StreamForge account.");

        } catch (Exception exception) {
            System.err.println(
                    "Twitch connection failed: "
                            + exception.getClass().getSimpleName()
            );

            return ResponseEntity.internalServerError()
                    .body("Unable to complete Twitch connection. Check the backend logs.");
        }
    }

    // ---------------------------------------------------------
    // CHECK TWITCH CONNECTION STATUS
    // ---------------------------------------------------------

    @GetMapping("/api/twitch/status")
    public ResponseEntity<?> twitchStatus(
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {
        String sessionToken = extractToken(authorization);

        if (sessionToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Missing StreamForge session token.");
        }

        var userId = sessionService.getUserIdFromToken(sessionToken);

        if (userId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Your StreamForge session is invalid or expired.");
        }

        List<TwitchStatusResponse> accounts = jdbcTemplate.query(
                """
                SELECT twitch_username, twitch_display_name
                FROM twitch_accounts
                WHERE user_id = ?
                """,
                (resultSet, rowNumber) -> new TwitchStatusResponse(
                        true,
                        resultSet.getString("twitch_username"),
                        resultSet.getString("twitch_display_name")
                ),
                userId.get()
        );

        if (accounts.isEmpty()) {
            return ResponseEntity.ok(
                    new TwitchStatusResponse(false, null, null)
            );
        }

        return ResponseEntity.ok(accounts.get(0));
    }

    // ---------------------------------------------------------
    // DISCONNECT TWITCH
    // ---------------------------------------------------------

    @DeleteMapping("/api/twitch/disconnect")
    public ResponseEntity<?> disconnectTwitch(
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {
        String sessionToken = extractToken(authorization);

        if (sessionToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Missing StreamForge session token.");
        }

        var userId = sessionService.getUserIdFromToken(sessionToken);

        if (userId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Your StreamForge session is invalid or expired.");
        }

        try {
            int deletedRows = jdbcTemplate.update(
                    "DELETE FROM twitch_accounts WHERE user_id = ?",
                    userId.get()
            );

            if (deletedRows == 0) {
                return ResponseEntity.ok(
                        new MessageResponse("No Twitch account was connected.")
                );
            }

            return ResponseEntity.ok(
                    new MessageResponse(
                            "Twitch was successfully disconnected from your StreamForge account."
                    )
            );

        } catch (Exception exception) {
            System.err.println(
                    "Twitch disconnection failed: "
                            + exception.getClass().getSimpleName()
            );

            return ResponseEntity.internalServerError()
                    .body("Unable to disconnect Twitch. Please try again.");
        }
    }

    // ---------------------------------------------------------
    // HELPERS
    // ---------------------------------------------------------

    private String extractToken(String authorization) {
        if (authorization == null
                || !authorization.startsWith("Bearer ")) {
            return null;
        }

        String token = authorization.substring(7).trim();

        return token.isBlank() ? null : token;
    }

    private void deleteOAuthState(String state) {
        jdbcTemplate.update(
                "DELETE FROM twitch_oauth_states WHERE state = ?",
                state
        );
    }

    public record TwitchStatusResponse(
            boolean connected,
            String username,
            String displayName
    ) {}

    public record MessageResponse(String message) {}
}
