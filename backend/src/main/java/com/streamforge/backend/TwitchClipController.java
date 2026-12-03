package com.streamforge.backend;

import com.streamforge.backend.auth.AuthSessionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
public class TwitchClipController {

    private final JdbcTemplate jdbcTemplate;
    private final AuthSessionService sessionService;
    private final TwitchTokenRefreshService tokenRefreshService;
    private final RestClient restClient = RestClient.create();

    @org.springframework.beans.factory.annotation.Value("${twitch.client-id}")
    private String clientId;

    @org.springframework.beans.factory.annotation.Value("${twitch.api-url}")
    private String apiUrl;

    public TwitchClipController(
            JdbcTemplate jdbcTemplate,
            AuthSessionService sessionService,
            TwitchTokenRefreshService tokenRefreshService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.sessionService = sessionService;
        this.tokenRefreshService = tokenRefreshService;
    }

    @GetMapping("/api/twitch/clips")
    public ResponseEntity<?> getClips(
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

        List<String> twitchIds = jdbcTemplate.query(
                "SELECT twitch_user_id FROM twitch_accounts WHERE user_id = ?",
                (rs, rowNum) -> rs.getString("twitch_user_id"),
                userId.get()
        );
        if (twitchIds.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Twitch account is connected.");
        }

        try {
            String accessToken = tokenRefreshService.getValidAccessToken(userId.get());
            List<TwitchClipRecord> clips = new ArrayList<>();
            String cursor = null;
            int pages = 0;

            do {
                UriComponentsBuilder builder = UriComponentsBuilder
                        .fromUriString(apiUrl + "/clips")
                        .queryParam("broadcaster_id", twitchIds.get(0))
                        .queryParam("first", 100);
                if (cursor != null && !cursor.isBlank()) {
                    builder.queryParam("after", cursor);
                }

                Map<?, ?> response = restClient.get()
                        .uri(builder.build().encode().toUriString())
                        .header("Client-Id", clientId)
                        .header("Authorization", "Bearer " + accessToken)
                        .retrieve()
                        .body(Map.class);

                if (response == null || !(response.get("data") instanceof List<?> data)) {
                    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                            .body("Twitch returned an invalid clips response.");
                }

                for (Object item : data) {
                    if (!(item instanceof Map<?, ?> clip)) continue;
                    clips.add(new TwitchClipRecord(
                            value(clip, "id"),
                            value(clip, "title"),
                            value(clip, "url"),
                            value(clip, "thumbnail_url"),
                            value(clip, "creator_name"),
                            value(clip, "created_at"),
                            clip.get("view_count") instanceof Number n ? n.intValue() : 0,
                            clip.get("duration") instanceof Number n ? n.doubleValue() : 0.0,
                            value(clip, "game_id"),
                            value(clip, "video_id")
                    ));
                }

                cursor = null;
                if (response.get("pagination") instanceof Map<?, ?> pagination) {
                    cursor = value(pagination, "cursor");
                }
                pages++;
                if (data.isEmpty()) cursor = null;
            } while (cursor != null && !cursor.isBlank() && pages < 5);

            return ResponseEntity.ok(clips);
        } catch (Exception exception) {
            System.err.println("Twitch clips retrieval failed: " + exception.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Unable to retrieve Twitch clips. The connection may need to be refreshed.");
        }
    }

    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) return null;
        String token = authorization.substring(7).trim();
        return token.isBlank() ? null : token;
    }

    private String value(Map<?, ?> map, String key) {
        return map.get(key) == null ? "" : map.get(key).toString();
    }

    public record TwitchClipRecord(
            String id,
            String title,
            String url,
            String thumbnailUrl,
            String creatorName,
            String createdAt,
            int viewCount,
            double duration,
            String gameId,
            String videoId
    ) {}
}
