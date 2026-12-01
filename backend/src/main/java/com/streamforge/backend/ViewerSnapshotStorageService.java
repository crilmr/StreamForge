package com.streamforge.backend;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;

@Service
public class ViewerSnapshotStorageService {

    private final JdbcTemplate jdbcTemplate;

    public ViewerSnapshotStorageService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Saves an individual viewer-count measurement for a stream. */
    public void saveSnapshot(long userId, String twitchStreamId, int viewerCount, Instant capturedAt) {
        if (twitchStreamId == null || twitchStreamId.isBlank()) {
            throw new IllegalArgumentException("Twitch stream ID cannot be empty.");
        }
        if (viewerCount < 0) {
            throw new IllegalArgumentException("Viewer count cannot be negative.");
        }

        Instant timestamp = capturedAt == null ? Instant.now() : capturedAt;
        jdbcTemplate.update(
                "INSERT INTO twitch_viewer_snapshots (user_id, twitch_stream_id, viewer_count, captured_at) VALUES (?, ?, ?, ?)",
                userId, twitchStreamId, viewerCount, Timestamp.from(timestamp)
        );
    }
}
