
package com.streamforge.backend;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;

@Service
public class TwitchStreamHistoryService {

    private final JdbcTemplate jdbcTemplate;

    public TwitchStreamHistoryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Save a new Twitch stream or update an existing stream record.
     * This method is designed to be called when Twitch stream data
     * is retrieved by the backend.
     */
    public void recordStreamSnapshot(
            long userId,
            String twitchStreamId,
            String streamTitle,
            String gameName,
            Instant startedAt,
            int currentViewers
    ) {

        if (twitchStreamId == null || twitchStreamId.isBlank()) {
            throw new IllegalArgumentException(
                    "Twitch stream ID cannot be empty."
            );
        }

        if (currentViewers < 0) {
            throw new IllegalArgumentException(
                    "Viewer count cannot be negative."
            );
        }

        jdbcTemplate.update(
                """
                INSERT INTO twitch_stream_history (
                    user_id,
                    twitch_stream_id,
                    stream_title,
                    game_name,
                    started_at,
                    peak_viewers,
                    average_viewers,
                    viewer_samples,
                    recorded_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, 1, CURRENT_TIMESTAMP)

                ON CONFLICT (user_id, twitch_stream_id)
                DO UPDATE SET
                    stream_title = EXCLUDED.stream_title,
                    game_name = EXCLUDED.game_name,
                    started_at = EXCLUDED.started_at,
                    peak_viewers = GREATEST(
                        twitch_stream_history.peak_viewers,
                        EXCLUDED.peak_viewers
                    ),
                    average_viewers =
                        (
                            twitch_stream_history.average_viewers
                            * twitch_stream_history.viewer_samples
                            + EXCLUDED.average_viewers
                        )
                        /
                        (
                            twitch_stream_history.viewer_samples + 1
                        ),
                    viewer_samples =
                        twitch_stream_history.viewer_samples + 1,
                    recorded_at = CURRENT_TIMESTAMP
                """,

                userId,
                twitchStreamId,
                streamTitle,
                gameName,
                startedAt == null ? null : Timestamp.from(startedAt),
                currentViewers,
                currentViewers
        );
    }

    /**
     * Mark a Twitch stream as ended.
     */
    public void endStream(
            long userId,
            String twitchStreamId,
            Instant endedAt
    ) {

        if (twitchStreamId == null || twitchStreamId.isBlank()) {
            throw new IllegalArgumentException(
                    "Twitch stream ID cannot be empty."
            );
        }

        jdbcTemplate.update(
                """
                UPDATE twitch_stream_history
                SET ended_at = ?,
                    recorded_at = CURRENT_TIMESTAMP
                WHERE user_id = ?
                  AND twitch_stream_id = ?
                  AND ended_at IS NULL
                """,

                endedAt == null ? Timestamp.from(Instant.now())
                        : Timestamp.from(endedAt),
                userId,
                twitchStreamId
        );
    }
}
