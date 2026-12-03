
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
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
    private final TwitchStreamHistoryService streamHistoryService;
    private final SecureRandom secureRandom = new SecureRandom();

    public TwitchController(
            JdbcTemplate jdbcTemplate,
            AuthSessionService sessionService,
            TokenEncryptionService encryptionService,
            TwitchStreamHistoryService streamHistoryService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.sessionService = sessionService;
        this.encryptionService = encryptionService;
        this.streamHistoryService = streamHistoryService;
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
                    .queryParam("scope", "moderator:read:followers user:read:chat")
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
    // RETRIEVE CONNECTED TWITCH PROFILE
    // ---------------------------------------------------------

    @GetMapping("/api/twitch/profile")
    public ResponseEntity<?> twitchProfile(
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

        List<String> encryptedTokens = jdbcTemplate.query(
                "SELECT access_token_encrypted FROM twitch_accounts WHERE user_id = ?",
                (resultSet, rowNumber) -> resultSet.getString("access_token_encrypted"),
                userId.get()
        );

        if (encryptedTokens.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("No Twitch account is connected to this StreamForge account.");
        }

        try {
            String accessToken = encryptionService.decrypt(encryptedTokens.get(0));

            Map<?, ?> userResponse = restClient.get()
                    .uri(apiUrl + "/users")
                    .header("Client-Id", clientId)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(Map.class);

            if (userResponse == null
                    || !(userResponse.get("data") instanceof List<?> users)
                    || users.isEmpty()) {
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body("Twitch did not return profile information.");
            }

            Map<?, ?> profile = (Map<?, ?>) users.get(0);
            String twitchUserId = profile.get("id") == null ? null : profile.get("id").toString();
            String username = profile.get("login") == null ? null : profile.get("login").toString();
            String displayName = profile.get("display_name") == null ? username : profile.get("display_name").toString();
            String profileImageUrl = profile.get("profile_image_url") == null ? null : profile.get("profile_image_url").toString();
            String description = profile.get("description") == null ? "" : profile.get("description").toString();

            return ResponseEntity.ok(new TwitchProfileResponse(
                    true, twitchUserId, username, displayName,
                    profileImageUrl, description,
                    username == null ? null : "https://www.twitch.tv/" + username
            ));

        } catch (Exception exception) {
            System.err.println(
                    "Twitch profile retrieval failed: "
                            + exception.getClass().getSimpleName()
            );
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Unable to retrieve your Twitch profile. The connection may need to be refreshed.");
        }
    }

    // ---------------------------------------------------------
    // CHECK WHETHER THE CONNECTED TWITCH ACCOUNT IS LIVE
    // ---------------------------------------------------------

    @GetMapping("/api/twitch/live")
    public ResponseEntity<?> twitchLiveStatus(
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

        List<TwitchAccountTokenData> accountData = jdbcTemplate.query(
                "SELECT twitch_user_id, access_token_encrypted FROM twitch_accounts WHERE user_id = ?",
                (resultSet, rowNumber) -> new TwitchAccountTokenData(
                        resultSet.getString("twitch_user_id"),
                        resultSet.getString("access_token_encrypted")
                ),
                userId.get()
        );

        if (accountData.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("No Twitch account is connected to this StreamForge account.");
        }

        try {
            TwitchAccountTokenData account = accountData.get(0);
            String accessToken = encryptionService.decrypt(account.encryptedAccessToken());

            String streamsUrl = UriComponentsBuilder
                    .fromUriString(apiUrl + "/streams")
                    .queryParam("user_id", account.twitchUserId())
                    .build()
                    .encode()
                    .toUriString();

            Map<?, ?> streamResponse = restClient.get()
                    .uri(streamsUrl)
                    .header("Client-Id", clientId)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(Map.class);

            if (streamResponse == null
                    || !(streamResponse.get("data") instanceof List<?> streams)) {
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body("Twitch returned an invalid live-status response.");
            }

            if (streams.isEmpty()) {
                // If previously recorded streams are still marked as active,
                // mark them as ended when Twitch reports the user offline.
                List<String> unfinishedStreams = jdbcTemplate.query(
                        "SELECT twitch_stream_id FROM twitch_stream_history WHERE user_id = ? AND ended_at IS NULL",
                        (resultSet, rowNumber) -> resultSet.getString("twitch_stream_id"),
                        userId.get()
                );

                for (String unfinishedStreamId : unfinishedStreams) {
                    streamHistoryService.endStream(
                            userId.get(), unfinishedStreamId, Instant.now()
                    );
                }

                return ResponseEntity.ok(new TwitchLiveResponse(
                        false, account.twitchUserId(), null, null,
                        null, null, null, null, null, null
                ));
            }

            Map<?, ?> stream = (Map<?, ?>) streams.get(0);
            String twitchStreamId = valueOrNull(stream, "id");
            String streamTitle = valueOrNull(stream, "title");
            String gameName = valueOrNull(stream, "game_name");
            String startedAtText = valueOrNull(stream, "started_at");
            int currentViewers = stream.get("viewer_count") instanceof Number number
                    ? number.intValue() : 0;

            Instant startedAt = startedAtText == null || startedAtText.isBlank()
                    ? null : Instant.parse(startedAtText);

            // Persist this live-stream snapshot for StreamForge analytics.
            if (twitchStreamId != null) {
                streamHistoryService.recordStreamSnapshot(
                        userId.get(), twitchStreamId, streamTitle, gameName,
                        startedAt, currentViewers
                );
            }

            return ResponseEntity.ok(new TwitchLiveResponse(
                    true,
                    account.twitchUserId(),
                    valueOrNull(stream, "user_login"),
                    valueOrNull(stream, "user_name"),
                    streamTitle,
                    gameName,
                    stream.get("viewer_count") instanceof Number number ? number.intValue() : null,
                    startedAtText,
                    valueOrNull(stream, "thumbnail_url"),
                    valueOrNull(stream, "language")
            ));

        } catch (Exception exception) {
            System.err.println(
                    "Twitch live-status retrieval failed: "
                            + exception.getClass().getSimpleName()
            );
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Unable to check Twitch live status. The connection may need to be refreshed.");
        }
    }

    private String valueOrNull(Map<?, ?> data, String key) {
        return data.get(key) == null ? null : data.get(key).toString();
    }

    private record TwitchAccountTokenData(
            String twitchUserId,
            String encryptedAccessToken
    ) {}

    public record TwitchLiveResponse(
            boolean live,
            String twitchUserId,
            String username,
            String displayName,
            String title,
            String gameName,
            Integer viewerCount,
            String startedAt,
            String thumbnailUrl,
            String language
    ) {}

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
    // IMPORT/SYNC PAST TWITCH BROADCASTS (VODS)
    // ---------------------------------------------------------

    @GetMapping("/api/twitch/videos/sync")
    public ResponseEntity<?> syncPastBroadcasts(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String sessionToken = extractToken(authorization);
        if (sessionToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Missing StreamForge session token.");
        }
        var userId = sessionService.getUserIdFromToken(sessionToken);
        if (userId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Your StreamForge session is invalid or expired.");
        }

        List<TwitchAccountTokenData> accountData = jdbcTemplate.query(
                "SELECT twitch_user_id, access_token_encrypted FROM twitch_accounts WHERE user_id = ?",
                (rs, rowNum) -> new TwitchAccountTokenData(rs.getString("twitch_user_id"), rs.getString("access_token_encrypted")),
                userId.get()
        );
        if (accountData.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Twitch account is connected.");
        }

        try {
            TwitchAccountTokenData account = accountData.get(0);
            String accessToken = encryptionService.decrypt(account.encryptedAccessToken());

            int imported = 0;
            int matched = 0;
            int pages = 0;
            String cursor = null;
            final int maxPages = 10; // Up to 1,000 broadcasts per refresh.

            do {
                UriComponentsBuilder urlBuilder = UriComponentsBuilder.fromUriString(apiUrl + "/videos")
                        .queryParam("user_id", account.twitchUserId())
                        .queryParam("first", 100)
                        .queryParam("type", "archive");
                if (cursor != null && !cursor.isBlank()) {
                    urlBuilder.queryParam("after", cursor);
                }

                Map<?, ?> response = restClient.get().uri(urlBuilder.build().encode().toUriString())
                        .header("Client-Id", clientId)
                        .header("Authorization", "Bearer " + accessToken)
                        .retrieve().body(Map.class);

                if (response == null || !(response.get("data") instanceof List<?> videos)) {
                    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                            .body("Twitch returned an invalid videos response.");
                }

                for (Object item : videos) {
                    if (!(item instanceof Map<?, ?> video)) continue;
                    String videoId = valueOrNull(video, "id");
                    String title = valueOrNull(video, "title");
                    String game = valueOrNull(video, "game_name"); // Twitch's standard Videos endpoint may omit this.
                    String createdText = valueOrNull(video, "created_at");
                    String durationText = valueOrNull(video, "duration");
                    Integer views = video.get("view_count") instanceof Number n ? n.intValue() : null;

                    if (videoId == null || createdText == null || durationText == null) continue;
                    Instant createdAt = Instant.parse(createdText);
                    long durationSeconds = parseTwitchDuration(durationText);
                    if (durationSeconds <= 0) continue;
                    Instant endedAt = createdAt.plusSeconds(durationSeconds);

                    // Prefer a direct video-ID match, then match tracked records close to the VOD start.
                    List<Long> matchingIds = jdbcTemplate.query(
                            """
                            SELECT id FROM twitch_stream_history
                            WHERE user_id = ? AND video_id = ?
                            LIMIT 1
                            """,
                            (rs, rowNum) -> rs.getLong("id"),
                            userId.get(), videoId
                    );

                    if (matchingIds.isEmpty()) {
                        matchingIds = jdbcTemplate.query(
                                """
                                SELECT id FROM twitch_stream_history
                                WHERE user_id = ?
                                  AND twitch_stream_id NOT LIKE 'vod:%'
                                  AND started_at BETWEEN ? AND ?
                                ORDER BY ABS(EXTRACT(EPOCH FROM (started_at - ?))) ASC
                                LIMIT 1
                                """,
                                (rs, rowNum) -> rs.getLong("id"),
                                userId.get(),
                                Timestamp.from(createdAt.minus(Duration.ofMinutes(20))),
                                Timestamp.from(createdAt.plus(Duration.ofMinutes(20))),
                                Timestamp.from(createdAt)
                        );
                    }

                    if (!matchingIds.isEmpty()) {
                        // Preserve viewer analytics collected by StreamForge. Update only VOD metadata.
                        jdbcTemplate.update(
                                """
                                UPDATE twitch_stream_history
                                SET stream_title = COALESCE(?, stream_title),
                                    game_name = COALESCE(?, game_name),
                                    ended_at = ?,
                                    duration_seconds_override = ?,
                                    video_id = ?,
                                    video_views = ?,
                                    stream_source = 'tracked'
                                WHERE id = ?
                                """,
                                title, game, Timestamp.from(endedAt), durationSeconds,
                                videoId, views, matchingIds.get(0)
                        );
                        matched++;
                        imported++;
                    } else {
                        // Imported VOD entries have no fabricated viewer analytics.
                        jdbcTemplate.update(
                                """
                                INSERT INTO twitch_stream_history
                                (user_id, twitch_stream_id, stream_title, game_name, started_at, ended_at,
                                 peak_viewers, average_viewers, viewer_samples, recorded_at,
                                 video_id, video_views, duration_seconds_override, stream_source)
                                VALUES (?, ?, ?, ?, ?, ?, 0, 0, 0, CURRENT_TIMESTAMP, ?, ?, ?, 'imported')
                                ON CONFLICT (user_id, twitch_stream_id) DO UPDATE SET
                                 stream_title = COALESCE(EXCLUDED.stream_title, twitch_stream_history.stream_title),
                                 game_name = COALESCE(EXCLUDED.game_name, twitch_stream_history.game_name),
                                 started_at = EXCLUDED.started_at,
                                 ended_at = EXCLUDED.ended_at,
                                 video_id = EXCLUDED.video_id,
                                 video_views = EXCLUDED.video_views,
                                 duration_seconds_override = EXCLUDED.duration_seconds_override,
                                 stream_source = 'imported'
                                """,
                                userId.get(), "vod:" + videoId, title, game,
                                Timestamp.from(createdAt), Timestamp.from(endedAt),
                                videoId, views, durationSeconds
                        );
                        imported++;
                    }
                }

                pages++;
                cursor = null;
                if (response.get("pagination") instanceof Map<?, ?> pagination) {
                    cursor = valueOrNull(pagination, "cursor");
                }
                if (videos.isEmpty()) cursor = null;
            } while (cursor != null && !cursor.isBlank() && pages < maxPages);

            return ResponseEntity.ok(new VideoSyncResponse(
                    true, imported, matched,
                    "Imported/updated " + imported + " Twitch broadcast(s); matched " + matched
                            + " tracked stream(s). Checked up to " + (pages * 100) + " broadcasts."
            ));
        } catch (Exception ex) {
            System.err.println("Twitch past-broadcast sync failed: " + ex.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Unable to sync past Twitch broadcasts.");
        }
    }

    private long parseTwitchDuration(String value) {
        if (value == null) return 0;
        long seconds = 0;
        Matcher matcher = Pattern.compile("(\\d+)([hms])").matcher(value);
        while (matcher.find()) {
            long amount = Long.parseLong(matcher.group(1));
            switch (matcher.group(2)) {
                case "h" -> seconds += amount * 3600;
                case "m" -> seconds += amount * 60;
                case "s" -> seconds += amount;
            }
        }
        return seconds;
    }

    public record VideoSyncResponse(boolean successful, int imported, int matchedTrackedStreams, String message) {}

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

    public record TwitchProfileResponse(
            boolean connected,
            String twitchUserId,
            String username,
            String displayName,
            String profileImageUrl,
            String description,
            String profileUrl
    ) {}

    public record TwitchStatusResponse(
            boolean connected,
            String username,
            String displayName
    ) {}

    public record MessageResponse(String message) {}
}
