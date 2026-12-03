package com.streamforge.backend;

import com.streamforge.backend.auth.AuthSessionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@RestController
public class TwitchChatActivityController {

    private final JdbcTemplate jdbcTemplate;
    private final AuthSessionService sessionService;

    public TwitchChatActivityController(
            JdbcTemplate jdbcTemplate,
            AuthSessionService sessionService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.sessionService = sessionService;
    }

    @GetMapping("/api/twitch/chat-activity")
    public ResponseEntity<?> getChatActivity(
            @RequestHeader(value = "Authorization", required = false)
            String authorization,
            @RequestParam(defaultValue = "1000") int limit
    ) {
        String token = extractToken(authorization);

        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Missing StreamForge session token.");
        }

        var userId = sessionService.getUserIdFromToken(token);

        if (userId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Your StreamForge session is invalid or expired.");
        }

        int safeLimit = Math.max(1, Math.min(limit, 5000));

        List<ChatActivityResponse> records = jdbcTemplate.query(
                """
                SELECT twitch_stream_id, minute_bucket, message_count
                FROM twitch_chat_activity
                WHERE user_id = ?
                ORDER BY minute_bucket ASC
                LIMIT ?
                """,
                (rs, rowNum) -> {
                    Timestamp minuteBucket = rs.getTimestamp("minute_bucket");
                    return new ChatActivityResponse(
                            rs.getString("twitch_stream_id"),
                            minuteBucket == null ? null : minuteBucket.toInstant(),
                            rs.getInt("message_count")
                    );
                },
                userId.get(),
                safeLimit
        );

        return ResponseEntity.ok(records);
    }

    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }

        String token = authorization.substring(7).trim();
        return token.isBlank() ? null : token;
    }

    public record ChatActivityResponse(
            String twitchStreamId,
            Instant minuteBucket,
            int messageCount
    ) {}
}
