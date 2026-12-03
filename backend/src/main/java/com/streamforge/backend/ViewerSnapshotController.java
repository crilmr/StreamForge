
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
public class ViewerSnapshotController {

    private final JdbcTemplate jdbcTemplate;
    private final AuthSessionService sessionService;

    public ViewerSnapshotController(
            JdbcTemplate jdbcTemplate,
            AuthSessionService sessionService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.sessionService = sessionService;
    }

    @GetMapping("/api/twitch/viewer-snapshots")
    public ResponseEntity<?> getViewerSnapshots(
            @RequestHeader(value = "Authorization", required = false) String authorization,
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

        List<ViewerSnapshotResponse> snapshots = jdbcTemplate.query(
                """
                SELECT s.twitch_stream_id,
                       s.viewer_count,
                       s.captured_at,
                       h.stream_title,
                       h.game_name
                FROM (
                    SELECT twitch_stream_id,
                           viewer_count,
                           captured_at,
                           user_id
                    FROM twitch_viewer_snapshots
                    WHERE user_id = ?
                    ORDER BY captured_at DESC
                    LIMIT ?
                ) s
                LEFT JOIN twitch_stream_history h
                  ON h.user_id = s.user_id
                 AND h.twitch_stream_id = s.twitch_stream_id
                ORDER BY s.captured_at ASC
                """,
                (rs, rowNum) -> {
                    Timestamp capturedAt = rs.getTimestamp("captured_at");

                    return new ViewerSnapshotResponse(
                            rs.getString("twitch_stream_id"),
                            rs.getInt("viewer_count"),
                            capturedAt == null ? null : capturedAt.toInstant(),
                            rs.getString("stream_title"),
                            rs.getString("game_name")
                    );
                },
                userId.get(), safeLimit
        );

        return ResponseEntity.ok(snapshots);
    }

    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }

        String token = authorization.substring(7).trim();
        return token.isBlank() ? null : token;
    }

    public record ViewerSnapshotResponse(
            String twitchStreamId,
            int viewerCount,
            Instant capturedAt,
            String streamTitle,
            String gameName
    ) {}
}
