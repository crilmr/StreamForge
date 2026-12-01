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
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@RestController
public class StreamHistoryController {

    private final JdbcTemplate jdbcTemplate;
    private final AuthSessionService sessionService;

    public StreamHistoryController(JdbcTemplate jdbcTemplate, AuthSessionService sessionService) {
        this.jdbcTemplate = jdbcTemplate;
        this.sessionService = sessionService;
    }

    @GetMapping("/api/twitch/history")
    public ResponseEntity<?> getStreamHistory(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "50") int limit) {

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

        int safeLimit = Math.max(1, Math.min(limit, 200));

        List<StreamHistoryResponse> history = jdbcTemplate.query(
                """
                SELECT twitch_stream_id, stream_title, game_name,
                       started_at, ended_at, peak_viewers,
                       average_viewers, viewer_samples, recorded_at,
                       video_id, video_views, duration_seconds_override, stream_source
                FROM twitch_stream_history
                WHERE user_id = ?
                ORDER BY started_at DESC NULLS LAST, recorded_at DESC
                LIMIT ?
                """,
                (rs, rowNum) -> {
                    Timestamp startedTimestamp = rs.getTimestamp("started_at");
                    Timestamp endedTimestamp = rs.getTimestamp("ended_at");
                    Instant startedAt = startedTimestamp == null ? null : startedTimestamp.toInstant();
                    Instant endedAt = endedTimestamp == null ? null : endedTimestamp.toInstant();

                    Long durationOverride = rs.getObject("duration_seconds_override") == null
                            ? null : ((Number) rs.getObject("duration_seconds_override")).longValue();
                    Long durationSeconds = durationOverride != null ? durationOverride
                            : startedAt != null && endedAt != null
                            ? Duration.between(startedAt, endedAt).getSeconds() : null;

                    Timestamp recordedTimestamp = rs.getTimestamp("recorded_at");
                    String source = rs.getString("stream_source");
                    int samplesStored = rs.getInt("viewer_samples");

                    // Imported VODs do not have historical live-viewer analytics unless
                    // StreamForge actually recorded those samples. Do not expose placeholder
                    // database zeros as if they were real measurements.
                    boolean analyticsRecorded = "tracked".equalsIgnoreCase(source)
                            && samplesStored > 0;

                    Integer peakViewers = analyticsRecorded
                            ? (Integer) rs.getObject("peak_viewers") : null;
                    Integer averageViewers = analyticsRecorded
                            ? (Integer) rs.getObject("average_viewers") : null;
                    Integer viewerSamples = analyticsRecorded ? samplesStored : null;

                    return new StreamHistoryResponse(
                            rs.getString("twitch_stream_id"),
                            rs.getString("stream_title"),
                            rs.getString("game_name"),
                            startedAt,
                            endedAt,
                            durationSeconds,
                            peakViewers,
                            averageViewers,
                            viewerSamples,
                            recordedTimestamp == null ? null : recordedTimestamp.toInstant(),
                            rs.getString("video_id"),
                            (Integer) rs.getObject("video_views"),
                            source,
                            analyticsRecorded
                    );
                },
                userId.get(), safeLimit
        );

        return ResponseEntity.ok(history);
    }

    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        String token = authorization.substring(7).trim();
        return token.isBlank() ? null : token;
    }

    public record StreamHistoryResponse(
            String twitchStreamId,
            String streamTitle,
            String gameName,
            Instant startedAt,
            Instant endedAt,
            Long durationSeconds,
            Integer peakViewers,
            Integer averageViewers,
            Integer viewerSamples,
            Instant recordedAt,
            String videoId,
            Integer videoViews,
            String streamSource,
            boolean analyticsRecorded
    ) {}
}
