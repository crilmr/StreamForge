package com.streamforge.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TwitchChatEventSubService {

    private static final String EVENTSUB_URL =
            "wss://eventsub.wss.twitch.tv/ws";

    private final JdbcTemplate jdbcTemplate;
    private final TwitchChatActivityStorageService storageService;
    private final TwitchTokenRefreshService tokenRefreshService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final RestClient restClient;

    private final Map<Long, WebSocket> connections =
            new ConcurrentHashMap<>();

    @Value("${twitch.client-id}")
    private String clientId;

    @Value("${twitch.api-url}")
    private String apiUrl;

    public TwitchChatEventSubService(
            JdbcTemplate jdbcTemplate,
            TwitchChatActivityStorageService storageService,
            TwitchTokenRefreshService tokenRefreshService,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.storageService = storageService;
        this.tokenRefreshService = tokenRefreshService;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newHttpClient();
        this.restClient = RestClient.create();
    }

    /**
     * Check live Twitch accounts and connect to chat.
     */
    @Scheduled(fixedDelay = 60000, initialDelay = 30000)
    public void checkLiveAccounts() {

        List<LiveAccount> liveAccounts = jdbcTemplate.query(
                """
                SELECT a.user_id,
                       a.twitch_user_id,
                       h.twitch_stream_id
                FROM twitch_accounts a
                INNER JOIN twitch_stream_history h
                    ON h.user_id = a.user_id
                WHERE h.ended_at IS NULL
                  AND h.twitch_stream_id NOT LIKE 'vod:%'
                """,
                (rs, rowNum) -> new LiveAccount(
                        rs.getLong("user_id"),
                        rs.getString("twitch_user_id"),
                        rs.getString("twitch_stream_id")
                )
        );

        Map<Long, LiveAccount> activeAccounts =
                new ConcurrentHashMap<>();

        for (LiveAccount account : liveAccounts) {
            activeAccounts.put(account.streamForgeUserId(), account);

            if (!connections.containsKey(account.streamForgeUserId())) {
                connectAccount(account);
            }
        }

        // Close connections for accounts that are no longer live.
        for (Map.Entry<Long, WebSocket> entry : connections.entrySet()) {
            if (!activeAccounts.containsKey(entry.getKey())) {
                WebSocket socket = connections.remove(entry.getKey());

                if (socket != null) {
                    socket.sendClose(
                            WebSocket.NORMAL_CLOSURE,
                            "Stream ended"
                    );
                }
            }
        }
    }

    private void connectAccount(LiveAccount account) {

        try {
            String accessToken =
                    tokenRefreshService.getValidAccessToken(
                            account.streamForgeUserId()
                    );

            ChatListener listener = new ChatListener(account, accessToken);

            httpClient.newWebSocketBuilder()
                    .buildAsync(
                            URI.create(EVENTSUB_URL),
                            listener
                    )
                    .thenAccept(socket -> {
                        connections.put(
                                account.streamForgeUserId(),
                                socket
                        );
                    })
                    .exceptionally(exception -> {
                        System.err.println(
                                "Twitch chat connection failed: "
                                        + exception.getClass().getSimpleName()
                        );
                        return null;
                    });


        } catch (Exception exception) {
            System.err.println(
                    "Could not start Twitch chat for account: "
                            + exception.getClass().getSimpleName()
            );
        }
    }

    private void subscribeToChat(
            String sessionId,
            LiveAccount account,
            String accessToken
    ) {

        Map<String, Object> request = Map.of(
                "type", "channel.chat.message",
                "version", "1",
                "condition", Map.of(
                        "broadcaster_user_id", account.twitchUserId(),
                        "user_id", account.twitchUserId()
                ),
                "transport", Map.of(
                        "method", "websocket",
                        "session_id", sessionId
                )
        );

        restClient.post()
                .uri(apiUrl + "/eventsub/subscriptions")
                .header("Client-Id", clientId)
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json")
                .body(request)
                .retrieve()
                .toBodilessEntity();

        System.out.println(
                "StreamForge subscribed to Twitch chat for user "
                        + account.twitchUserId()
        );
    }

    private void processChatMessage(
            JsonNode root,
            LiveAccount account
    ) {

        JsonNode metadata = root.path("metadata");
        JsonNode event = root.path("payload").path("event");

        String eventId = metadata.path("message_id").asText(null);
        String messageId = event.path("message_id").asText(null);
        String broadcasterId =
                event.path("broadcaster_user_id").asText(null);

        if (eventId == null
                || messageId == null
                || !account.twitchUserId().equals(broadcasterId)) {
            return;
        }

        String timestampText =
                metadata.path("message_timestamp").asText(null);

        if (timestampText == null || timestampText.isBlank()) {
            return;
        }

        Instant messageTime;

        try {
            messageTime = Instant.parse(timestampText);
        } catch (Exception exception) {
            return;
        }

        storageService.recordMessage(
                eventId,
                account.streamForgeUserId(),
                account.twitchUserId(),
                account.twitchStreamId(),
                messageTime
        );
    }

    private class ChatListener implements WebSocket.Listener {

        private final LiveAccount account;
        private final StringBuilder messageBuffer = new StringBuilder();
        private final String accessToken;
        private final WebSocket previousSocket;

        ChatListener(LiveAccount account, String accessToken) {
            this(account, accessToken, null);
        }

        ChatListener(LiveAccount account, String accessToken, WebSocket previousSocket) {
            this.account = account;
            this.accessToken = accessToken;
            this.previousSocket = previousSocket;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(
                WebSocket webSocket,
                CharSequence data,
                boolean last
        ) {

            messageBuffer.append(data);

            if (last) {
                handleMessage(webSocket, messageBuffer.toString());
                messageBuffer.setLength(0);
            }

            webSocket.request(1);
            return null;
        }

        private void handleMessage(
                WebSocket webSocket,
                String message
        ) {

            try {
                JsonNode root = objectMapper.readTree(message);

                String messageType = root
                        .path("metadata")
                        .path("message_type")
                        .asText("");

                if ("session_welcome".equals(messageType)) {

                    String sessionId = root
                            .path("payload")
                            .path("session")
                            .path("id")
                            .asText(null);

                    if (sessionId != null && accessToken != null) {
                        if (previousSocket == null) {
                            subscribeToChat(sessionId, account, accessToken);
                        } else {
                            // Twitch transfers the existing subscriptions to this
                            // reconnect session. Do not create duplicate subscriptions.
                            connections.put(account.streamForgeUserId(), webSocket);
                            previousSocket.sendClose(
                                    WebSocket.NORMAL_CLOSURE,
                                    "Twitch EventSub reconnect completed"
                            );
                        }
                    }

                } else if ("notification".equals(messageType)) {

                    String subscriptionType = root
                            .path("payload")
                            .path("subscription")
                            .path("type")
                            .asText("");

                    if ("channel.chat.message".equals(subscriptionType)) {
                        processChatMessage(root, account);
                    }

                } else if ("session_reconnect".equals(messageType)) {
                    String reconnectUrl = root.path("payload")
                            .path("session")
                            .path("reconnect_url")
                            .asText(null);

                    if (reconnectUrl != null && !reconnectUrl.isBlank()) {
                        System.out.println(
                                "Twitch requested a chat connection reconnect."
                        );

                        httpClient.newWebSocketBuilder()
                                .buildAsync(
                                        URI.create(reconnectUrl),
                                        new ChatListener(account, accessToken, webSocket)
                                )
                                .exceptionally(error -> {
                                    System.err.println(
                                            "Twitch EventSub reconnect failed: "
                                                    + error.getClass().getSimpleName()
                                    );
                                    return null;
                                });
                    }
                }

            } catch (Exception exception) {
                System.err.println(
                        "Twitch chat event processing failed: "
                                + exception.getClass().getSimpleName()
                );
            }
        }

        @Override
        public CompletionStage<?> onPing(
                WebSocket webSocket,
                java.nio.ByteBuffer message
        ) {
            webSocket.request(1);
            return webSocket.sendPong(message);
        }

        @Override
        public CompletionStage<?> onClose(
                WebSocket webSocket,
                int statusCode,
                String reason
        ) {
            connections.remove(account.streamForgeUserId(), webSocket);

            System.out.println(
                    "Twitch chat connection closed for user "
                            + account.twitchUserId()
            );

            return null;
        }

        @Override
        public void onError(
                WebSocket webSocket,
                Throwable error
        ) {
            connections.remove(account.streamForgeUserId(), webSocket);

            System.err.println(
                    "Twitch chat WebSocket error: "
                            + error.getClass().getSimpleName()
            );
        }
    }

    private record LiveAccount(
            long streamForgeUserId,
            String twitchUserId,
            String twitchStreamId
    ) {}
}
