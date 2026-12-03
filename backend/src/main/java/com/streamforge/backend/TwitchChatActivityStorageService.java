package com.streamforge.backend;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;

@Service
public class TwitchChatActivityStorageService {

    private final JdbcTemplate jdbcTemplate;

    public TwitchChatActivityStorageService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Records one chat message in its corresponding one-minute bucket.
     * Duplicate Twitch events are ignored.
     */
    @Transactional
    public void recordMessage(
            String eventId,
            long streamForgeUserId,
            String twitchUserId,
            String twitchStreamId,
            Instant messageTime
    ) {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("Chat event ID cannot be empty.");
        }

        if (streamForgeUserId <= 0) {
            throw new IllegalArgumentException("StreamForge user ID is invalid.");
        }

        if (twitchUserId == null || twitchUserId.isBlank()) {
            throw new IllegalArgumentException("Twitch user ID cannot be empty.");
        }

        if (twitchStreamId == null || twitchStreamId.isBlank()) {
            throw new IllegalArgumentException("Twitch stream ID cannot be empty.");
        }

        if (messageTime == null) {
            throw new IllegalArgumentException("Chat message time cannot be empty.");
        }

        // Register the event first. A duplicate event ID is ignored.
        int inserted = jdbcTemplate.update(
                """
                INSERT INTO twitch_chat_event_receipts (event_id)
                VALUES (?)
                ON CONFLICT (event_id) DO NOTHING
                """,
                eventId
        );

        // Do not count an event Twitch has already delivered.
        if (inserted == 0) {
            return;
        }

        // Add one message to the correct one-minute activity bucket.
        jdbcTemplate.update(
                """
                INSERT INTO twitch_chat_activity (
                    user_id,
                    twitch_user_id,
                    twitch_stream_id,
                    minute_bucket,
                    message_count
                )
                VALUES (?, ?, ?, date_trunc('minute', ?::timestamptz), 1)

                ON CONFLICT (user_id, twitch_stream_id, minute_bucket)
                DO UPDATE SET
                    message_count =
                        twitch_chat_activity.message_count + 1
                """,
                streamForgeUserId,
                twitchUserId,
                twitchStreamId,
                Timestamp.from(messageTime)
        );
    }
}
