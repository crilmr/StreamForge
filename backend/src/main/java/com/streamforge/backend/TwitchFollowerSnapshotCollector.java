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
public class TwitchFollowerSnapshotCollector {

    private final JdbcTemplate jdbcTemplate;
    private final TokenEncryptionService encryptionService;
    private final RestClient restClient = RestClient.create();

    @Value("${twitch.client-id}")
    private String clientId;

    @Value("${twitch.api-url}")
    private String apiUrl;

    public TwitchFollowerSnapshotCollector(
            JdbcTemplate jdbcTemplate,
            TokenEncryptionService encryptionService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.encryptionService = encryptionService;
    }

    // Collect follower counts every five minutes.
    @Scheduled(fixedDelay = 300000, initialDelay = 20000)
    public void collectFollowerSnapshots() {

        List<ConnectedAccount> accounts = jdbcTemplate.query(
                """
                SELECT user_id, twitch_user_id, access_token_encrypted
                FROM twitch_accounts
                """,
                (rs, rowNum) -> new ConnectedAccount(
                        rs.getLong("user_id"),
                        rs.getString("twitch_user_id"),
                        rs.getString("access_token_encrypted")
                )
        );

        for (ConnectedAccount account : accounts) {
            try {
                collectForAccount(account);
            } catch (Exception exception) {
                System.err.println(
                        "Follower snapshot collection failed: "
                                + exception.getClass().getSimpleName()
                );
            }
        }
    }

    private void collectForAccount(ConnectedAccount account) {

        String accessToken =
                encryptionService.decrypt(account.encryptedAccessToken());

        String followersUrl = UriComponentsBuilder
                .fromUriString(apiUrl + "/channels/followers")
                .queryParam("broadcaster_id", account.twitchUserId())
                .build()
                .encode()
                .toUriString();

        Map<?, ?> response = restClient.get()
                .uri(followersUrl)
                .header("Client-Id", clientId)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(Map.class);

        if (response == null || !(response.get("total") instanceof Number total)) {
            return;
        }

        int followerCount = total.intValue();

        jdbcTemplate.update(
                """
                INSERT INTO twitch_follower_snapshots
                    (user_id, twitch_user_id, follower_count, captured_at)
                VALUES (?, ?, ?, ?)
                """,
                account.streamForgeUserId(),
                account.twitchUserId(),
                followerCount,
                java.sql.Timestamp.from(Instant.now())
        );
    }

    private record ConnectedAccount(
            long streamForgeUserId,
            String twitchUserId,
            String encryptedAccessToken
    ) {}
}
