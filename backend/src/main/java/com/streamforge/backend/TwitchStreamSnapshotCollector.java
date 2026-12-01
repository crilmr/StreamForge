package com.streamforge.backend;

import com.streamforge.backend.services.TokenEncryptionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class TwitchStreamSnapshotCollector {

    private final JdbcTemplate jdbcTemplate;
    private final TokenEncryptionService encryptionService;
    private final TwitchStreamHistoryService historyService;
    private final ViewerSnapshotStorageService viewerSnapshotStorageService;
    private final RestClient restClient = RestClient.create();

    @Value("${twitch.client-id}")
    private String clientId;

    @Value("${twitch.api-url}")
    private String apiUrl;

    public TwitchStreamSnapshotCollector(
            JdbcTemplate jdbcTemplate,
            TokenEncryptionService encryptionService,
            TwitchStreamHistoryService historyService,
            ViewerSnapshotStorageService viewerSnapshotStorageService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.encryptionService = encryptionService;
        this.historyService = historyService;
        this.viewerSnapshotStorageService = viewerSnapshotStorageService;
    }

    // Check connected Twitch accounts once per minute.
    @Scheduled(fixedDelay = 60000, initialDelay = 15000)
    public void collectLiveStreamSnapshots() {
        List<ConnectedTwitchAccount> accounts = jdbcTemplate.query(
                "SELECT user_id, twitch_user_id, access_token_encrypted FROM twitch_accounts",
                (rs, rowNum) -> new ConnectedTwitchAccount(
                        rs.getLong("user_id"),
                        rs.getString("twitch_user_id"),
                        rs.getString("access_token_encrypted")
                )
        );

        for (ConnectedTwitchAccount account : accounts) {
            try {
                collectForAccount(account);
            } catch (Exception exception) {
                // Continue collecting for other accounts if one account fails.
                System.err.println("Twitch snapshot collection failed for a connected account: "
                        + exception.getClass().getSimpleName());
            }
        }
    }

    private void collectForAccount(ConnectedTwitchAccount account) {
        String accessToken = encryptionService.decrypt(account.encryptedAccessToken());

        String streamsUrl = UriComponentsBuilder
                .fromUriString(apiUrl + "/streams")
                .queryParam("user_id", account.twitchUserId())
                .build()
                .encode()
                .toUriString();

        Map<?, ?> response = restClient.get()
                .uri(streamsUrl)
                .header("Client-Id", clientId)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(Map.class);

        if (response == null || !(response.get("data") instanceof List<?> streams)) {
            // Do not mark streams ended when Twitch returns an invalid response.
            return;
        }

        if (streams.isEmpty()) {
            // Twitch successfully confirmed this account is offline.
            List<String> activeStreamIds = jdbcTemplate.query(
                    "SELECT twitch_stream_id FROM twitch_stream_history WHERE user_id = ? AND ended_at IS NULL",
                    (rs, rowNum) -> rs.getString("twitch_stream_id"),
                    account.streamForgeUserId()
            );

            for (String streamId : activeStreamIds) {
                historyService.endStream(account.streamForgeUserId(), streamId, Instant.now());
            }
            return;
        }

        Map<?, ?> stream = (Map<?, ?>) streams.get(0);
        Object streamIdValue = stream.get("id");
        Object viewerValue = stream.get("viewer_count");

        if (streamIdValue == null || !(viewerValue instanceof Number viewerNumber)) {
            return;
        }

        String streamId = streamIdValue.toString();
        String title = stream.get("title") == null ? "" : stream.get("title").toString();
        String gameName = stream.get("game_name") == null ? "" : stream.get("game_name").toString();
        Instant startedAt = null;

        if (stream.get("started_at") != null) {
            try {
                startedAt = Instant.parse(stream.get("started_at").toString());
            } catch (Exception ignored) {
                // Keep startedAt null if Twitch's timestamp cannot be parsed.
            }
        }

        Instant capturedAt = Instant.now();

        historyService.recordStreamSnapshot(
                account.streamForgeUserId(),
                streamId,
                title,
                gameName,
                startedAt,
                viewerNumber.intValue()
        );

        // Store the individual timestamped reading for the Analytics viewer trend chart.
        viewerSnapshotStorageService.saveSnapshot(
                account.streamForgeUserId(),
                streamId,
                viewerNumber.intValue(),
                capturedAt
        );
    }

    private record ConnectedTwitchAccount(
            long streamForgeUserId,
            String twitchUserId,
            String encryptedAccessToken
    ) {}
}
