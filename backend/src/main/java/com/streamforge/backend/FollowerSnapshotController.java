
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
public class FollowerSnapshotController {

    private final JdbcTemplate jdbcTemplate;
    private final AuthSessionService sessionService;

    public FollowerSnapshotController(
            JdbcTemplate jdbcTemplate,
            AuthSessionService sessionService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.sessionService = sessionService;
    }

    @GetMapping("/api/twitch/follower-snapshots")
    public ResponseEntity<?> getFollowerSnapshots(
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

        List<FollowerSnapshotResponse> snapshots = jdbcTemplate.query(
                """
                SELECT twitch_user_id, follower_count, captured_at
                FROM twitch_follower_snapshots
                WHERE user_id = ?
                ORDER BY captured_at ASC
                LIMIT ?
                """,
                (rs, rowNum) -> {
                    Timestamp capturedAt = rs.getTimestamp("captured_at");

                    return new FollowerSnapshotResponse(
                            rs.getString("twitch_user_id"),
                            rs.getInt("follower_count"),
                            capturedAt == null
                                    ? null : capturedAt.toInstant()
                    );
                },
                userId.get(),
                safeLimit
        );

        return ResponseEntity.ok(snapshots);
    }

    private String extractToken(String authorization) {
        if (authorization == null ||
                !authorization.startsWith("Bearer ")) {
            return null;
        }

        String token = authorization.substring(7).trim();
        return token.isBlank() ? null : token;
    }

    public record FollowerSnapshotResponse(
            String twitchUserId,
            int followerCount,
            Instant capturedAt
    ) {}
}
