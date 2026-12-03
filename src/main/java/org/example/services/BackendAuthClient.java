
package org.example.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class BackendAuthClient {

    private static final String BASE_URL = "http://localhost:8080";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public BackendAuthClient() {
        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        objectMapper = new ObjectMapper();
    }

    // ------------------------- LOGIN -------------------------

    public LoginResult login(String email, String password) {
        try {
            String body = objectMapper.writeValueAsString(
                    new LoginRequest(email, password)
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/auth/login"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            JsonNode json = objectMapper.readTree(response.body());

            if (response.statusCode() == 200) {
                return new LoginResult(
                        true,
                        json.path("sessionToken").asText(),
                        json.path("userId").asLong(),
                        json.path("username").asText(),
                        json.path("email").asText(),
                        json.path("expiresAt").asText(),
                        "Login successful."
                );
            }

            return LoginResult.failure(
                    json.path("message").asText("Unable to log in.")
            );

        } catch (Exception e) {
            return LoginResult.failure(
                    "Could not connect to StreamForge backend. "
                            + "Make sure the backend is running."
            );
        }
    }

    // ------------------------- REGISTRATION -------------------------

    public RegistrationResult register(
            String username,
            String email,
            String password
    ) {
        try {
            String body = objectMapper.writeValueAsString(
                    new RegistrationRequest(username, email, password)
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/auth/register"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            JsonNode json = objectMapper.readTree(response.body());

            if (response.statusCode() == 201) {
                return new RegistrationResult(
                        true,
                        json.path("userId").asLong(),
                        json.path("username").asText(),
                        json.path("email").asText(),
                        json.path("message").asText(
                                "Account created successfully."
                        )
                );
            }

            return RegistrationResult.failure(
                    json.path("message").asText(
                            "Unable to create your account."
                    )
            );

        } catch (Exception e) {
            return RegistrationResult.failure(
                    "Could not connect to StreamForge backend. "
                            + "Make sure the backend is running."
            );
        }
    }

    // ------------------------- SESSION VERIFICATION -------------------------

    public boolean verifySession(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return false;
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/auth/session"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            return response.statusCode() == 200;

        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------- LOGOUT -------------------------

    public boolean logout(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return false;
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/auth/logout"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + sessionToken)
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            return response.statusCode() == 200;

        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------- CONNECT TWITCH -------------------------

    public TwitchActionResult connectTwitch(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return TwitchActionResult.failure(
                    "Your StreamForge session is missing."
            );
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/connect"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() == 302) {
                String authorizationUrl = response.headers()
                        .firstValue("Location")
                        .orElse("");

                if (!authorizationUrl.isBlank()) {
                    java.awt.Desktop.getDesktop().browse(
                            URI.create(authorizationUrl)
                    );

                    return new TwitchActionResult(
                            true,
                            "Twitch authorization opened in your browser."
                    );
                }
            }

            return TwitchActionResult.failure(
                    "Unable to start Twitch authorization."
            );

        } catch (Exception e) {
            return TwitchActionResult.failure(
                    "Could not open Twitch authorization."
            );
        }
    }

    // ------------------------- TWITCH STATUS -------------------------

    public TwitchStatusResult getTwitchStatus(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return TwitchStatusResult.failure(
                    "Your StreamForge session is missing."
            );
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/status"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            JsonNode json = objectMapper.readTree(response.body());

            if (response.statusCode() == 200) {
                boolean connected = json.path("connected").asBoolean(false);

                return new TwitchStatusResult(
                        true,
                        connected,
                        json.path("username").asText(""),
                        json.path("displayName").asText(""),
                        connected
                                ? "Twitch account connected."
                                : "No Twitch account is connected."
                );
            }

            return TwitchStatusResult.failure(
                    json.path("message").asText(
                            "Unable to check Twitch connection."
                    )
            );

        } catch (Exception e) {
            return TwitchStatusResult.failure(
                    "Could not check Twitch connection. "
                            + "Make sure the backend is running."
            );
        }
    }


    // ------------------------- TWITCH PROFILE -------------------------

    public TwitchProfileResult getTwitchProfile(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return TwitchProfileResult.failure(
                    "Your StreamForge session is missing."
            );
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/profile"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString()
            );

            JsonNode json = objectMapper.readTree(response.body());
            if (response.statusCode() == 200) {
                return new TwitchProfileResult(
                        true, json.path("twitchUserId").asText(""),
                        json.path("username").asText(""),
                        json.path("displayName").asText(""),
                        json.path("profileImageUrl").asText(""),
                        json.path("description").asText(""),
                        json.path("profileUrl").asText(""),
                        json.path("message").asText("Twitch profile retrieved.")
                );
            }

            return TwitchProfileResult.failure(
                    json.path("message").asText("Unable to retrieve Twitch profile.")
            );
        } catch (Exception e) {
            return TwitchProfileResult.failure(
                    "Could not retrieve Twitch profile. Make sure the backend is running."
            );
        }
    }

    // ------------------------- TWITCH LIVE STATUS -------------------------

    public TwitchLiveResult getTwitchLiveStatus(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return TwitchLiveResult.failure("Your StreamForge session is missing.");
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/live"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString()
            );

            JsonNode json = response.body().isBlank()
                    ? objectMapper.createObjectNode()
                    : objectMapper.readTree(response.body());

            if (response.statusCode() == 200) {
                return new TwitchLiveResult(
                        true, json.path("live").asBoolean(false),
                        json.path("twitchUserId").asText(""),
                        json.path("username").asText(""),
                        json.path("displayName").asText(""),
                        json.path("title").asText(""),
                        json.path("gameName").asText(""),
                        json.path("viewerCount").isNumber() ? json.path("viewerCount").asInt() : null,
                        json.path("startedAt").asText(""),
                        json.path("thumbnailUrl").asText(""),
                        json.path("language").asText(""),
                        json.path("message").asText(
                                json.path("live").asBoolean(false) ? "Twitch stream is live." : "Twitch stream is offline."
                        )
                );
            }

            return TwitchLiveResult.failure(
                    response.body().isBlank() ? "Unable to check Twitch live status." : response.body()
            );

        } catch (Exception e) {
            return TwitchLiveResult.failure(
                    "Could not check Twitch live status. Make sure the backend is running."
            );
        }
    }

    // ------------------------- STREAM HISTORY -------------------------

    public StreamHistoryResult getStreamHistory(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return StreamHistoryResult.failure("Your StreamForge session is missing.");
        }

        try {
            List<StreamHistoryRecord> allRecords = new ArrayList<>();
            int pageSize = 500;
            int offset = 0;

            while (true) {
                URI uri = URI.create(BASE_URL + "/api/twitch/history?limit="
                        + pageSize + "&offset=" + offset);
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(uri)
                        .timeout(Duration.ofSeconds(30))
                        .header("Authorization", "Bearer " + sessionToken)
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(
                        request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    return StreamHistoryResult.failure(
                            "Unable to retrieve stream history (HTTP "
                                    + response.statusCode() + ").");
                }

                JsonNode root = response.body().isBlank()
                        ? objectMapper.createArrayNode()
                        : objectMapper.readTree(response.body());

                JsonNode recordsNode = root;
                if (root.isObject()) {
                    if (root.has("streams")) recordsNode = root.path("streams");
                    else if (root.has("items")) recordsNode = root.path("items");
                    else if (root.has("content")) recordsNode = root.path("content");
                    else if (root.has("records")) recordsNode = root.path("records");
                }

                if (!recordsNode.isArray()) {
                    return StreamHistoryResult.failure(
                            "The stream-history response had an unexpected format.");
                }

                int received = 0;
                for (JsonNode node : recordsNode) {
                    allRecords.add(new StreamHistoryRecord(
                            node.path("twitchStreamId").asText(node.path("twitch_stream_id").asText("")),
                            node.path("streamTitle").asText(node.path("stream_title").asText("")),
                            node.path("gameName").asText(node.path("game_name").asText("")),
                            node.path("startedAt").asText(node.path("started_at").asText("")),
                            node.path("endedAt").asText(node.path("ended_at").asText("")),
                            node.path("durationSeconds").asLong(node.path("duration_seconds").asLong(0)),
                            node.path("peakViewers").asInt(node.path("peak_viewers").asInt(0)),
                            node.path("averageViewers").asInt(node.path("average_viewers").asInt(0)),
                            node.path("viewerSamples").asInt(node.path("viewer_samples").asInt(0)),
                            node.path("recordedAt").asText(node.path("recorded_at").asText("")),
                            node.path("videoId").asText(node.path("video_id").asText("")),
                            node.path("videoViews").isNull() ? null : node.path("videoViews").asInt(),
                            node.path("streamSource").asText(node.path("stream_source").asText("tracked"))
                    ));
                    received++;
                }

                if (received < pageSize) break;
                offset += received;
            }

            return new StreamHistoryResult(true, allRecords,
                    "Retrieved all " + allRecords.size() + " saved stream records.");
        } catch (Exception e) {
            return StreamHistoryResult.failure(
                    "Could not retrieve all stream history. Make sure the backend is running.");
        }
    }

    // ------------------------- VIEWER SNAPSHOTS -------------------------

    public ViewerSnapshotResult getViewerSnapshots(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return ViewerSnapshotResult.failure("Your StreamForge session is missing.");
        }

        try {
            List<ViewerSnapshotRecord> allSnapshots = new ArrayList<>();
            int pageSize = 500;
            int offset = 0;

            while (true) {
                URI uri = URI.create(BASE_URL + "/api/twitch/viewer-snapshots?limit="
                        + pageSize + "&offset=" + offset);
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(uri)
                        .timeout(Duration.ofSeconds(30))
                        .header("Authorization", "Bearer " + sessionToken)
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(
                        request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    return ViewerSnapshotResult.failure(
                            "Unable to retrieve viewer snapshots (HTTP "
                                    + response.statusCode() + ").");
                }

                JsonNode root = response.body().isBlank()
                        ? objectMapper.createArrayNode()
                        : objectMapper.readTree(response.body());

                if (!root.isArray()) {
                    return ViewerSnapshotResult.failure(
                            "The viewer-snapshot response had an unexpected format.");
                }

                int received = 0;
                for (JsonNode node : root) {
                    allSnapshots.add(new ViewerSnapshotRecord(
                            node.path("twitchStreamId").asText(""),
                            node.path("viewerCount").asInt(),
                            node.path("capturedAt").asText(""),
                            node.path("streamTitle").asText(""),
                            node.path("gameName").asText("")
                    ));
                    received++;
                }

                if (received < pageSize) break;
                offset += received;
            }

            return new ViewerSnapshotResult(true, allSnapshots,
                    "Retrieved all " + allSnapshots.size() + " saved viewer snapshots.");
        } catch (Exception e) {
            return ViewerSnapshotResult.failure(
                    "Could not retrieve all viewer snapshots. Make sure the backend is running.");
        }
    }

    // ------------------------- CHAT ACTIVITY -------------------------

    public ChatActivityResult getChatActivity(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return ChatActivityResult.failure("Your StreamForge session is missing.");
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/chat-activity?limit=5000"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                String message = "Unable to retrieve chat activity (HTTP "
                        + response.statusCode() + ").";
                try {
                    JsonNode error = objectMapper.readTree(response.body());
                    message = error.isTextual() ? error.asText()
                            : error.path("message").asText(message);
                } catch (Exception ignored) {
                    if (response.body() != null && !response.body().isBlank()) {
                        message = response.body();
                    }
                }
                return ChatActivityResult.failure(message);
            }

            JsonNode root = response.body().isBlank()
                    ? objectMapper.createArrayNode()
                    : objectMapper.readTree(response.body());

            if (!root.isArray()) {
                return ChatActivityResult.failure(
                        "The chat-activity response had an unexpected format.");
            }

            List<ChatActivityRecord> records = new ArrayList<>();
            for (JsonNode node : root) {
                records.add(new ChatActivityRecord(
                        node.path("twitchStreamId").asText(""),
                        node.path("minuteBucket").asText(""),
                        node.path("messageCount").asInt()
                ));
            }

            return new ChatActivityResult(true, records, "Chat activity retrieved.");
        } catch (Exception e) {
            return ChatActivityResult.failure(
                    "Could not retrieve chat activity. Make sure the backend is running.");
        }
    }

    // ------------------------- FOLLOWER SNAPSHOTS -------------------------

    public FollowerSnapshotResult getFollowerSnapshots(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return FollowerSnapshotResult.failure(
                    "Your StreamForge session is missing."
            );
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/follower-snapshots?limit=5000"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                String message = "Unable to retrieve follower snapshots (HTTP "
                        + response.statusCode() + ").";

                try {
                    JsonNode error = objectMapper.readTree(response.body());
                    message = error.path("message").asText(message);
                } catch (Exception ignored) {
                    // Keep the HTTP status message.
                }

                return FollowerSnapshotResult.failure(message);
            }

            JsonNode root = response.body().isBlank()
                    ? objectMapper.createArrayNode()
                    : objectMapper.readTree(response.body());

            if (!root.isArray()) {
                return FollowerSnapshotResult.failure(
                        "The follower-snapshot response had an unexpected format."
                );
            }

            List<FollowerSnapshotRecord> snapshots = new ArrayList<>();

            for (JsonNode node : root) {
                snapshots.add(new FollowerSnapshotRecord(
                        node.path("twitchUserId").asText(""),
                        node.path("followerCount").asInt(),
                        node.path("capturedAt").asText("")
                ));
            }

            return new FollowerSnapshotResult(
                    true,
                    snapshots,
                    "Follower snapshots retrieved."
            );

        } catch (Exception e) {
            return FollowerSnapshotResult.failure(
                    "Could not retrieve follower snapshots. "
                            + "Make sure the backend is running."
            );
        }
    }

    public VideoSyncResult syncPastBroadcasts(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return VideoSyncResult.failure("Your StreamForge session is missing.");
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/videos/sync"))
                    .timeout(Duration.ofSeconds(60))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return VideoSyncResult.failure("Broadcast sync failed (HTTP " + response.statusCode() + ").");
            }
            JsonNode json = objectMapper.readTree(response.body());
            return new VideoSyncResult(true, json.path("imported").asInt(),
                    json.path("matchedTrackedStreams").asInt(), json.path("message").asText("Sync complete."));
        } catch (Exception e) {
            return VideoSyncResult.failure("Could not sync past broadcasts. Make sure the backend and Twitch connection are available.");
        }
    }

    // ------------------------- TWITCH CLIPS -------------------------

    public TwitchClipsResult getTwitchClips(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return TwitchClipsResult.failure("Your StreamForge session is missing.");
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/clips"))
                    .timeout(Duration.ofSeconds(60))
                    .header("Authorization", "Bearer " + sessionToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString()
            );
            if (response.statusCode() != 200) {
                String message = "Unable to retrieve Twitch clips (HTTP "
                        + response.statusCode() + ").";
                try {
                    JsonNode error = objectMapper.readTree(response.body());
                    message = error.isTextual() ? error.asText()
                            : error.path("message").asText(message);
                } catch (Exception ignored) {
                    if (response.body() != null && !response.body().isBlank()) {
                        message = response.body();
                    }
                }
                return TwitchClipsResult.failure(message);
            }

            JsonNode root = objectMapper.readTree(response.body());
            if (!root.isArray()) {
                return TwitchClipsResult.failure("The Twitch clips response had an unexpected format.");
            }

            List<TwitchClipRecord> clips = new ArrayList<>();
            for (JsonNode node : root) {
                clips.add(new TwitchClipRecord(
                        node.path("id").asText(""),
                        node.path("title").asText("Untitled clip"),
                        node.path("url").asText(""),
                        node.path("thumbnailUrl").asText(""),
                        node.path("creatorName").asText(""),
                        node.path("createdAt").asText(""),
                        node.path("viewCount").asInt(),
                        node.path("duration").asDouble()
                ));
            }
            return new TwitchClipsResult(true, clips, "Retrieved " + clips.size() + " Twitch clip(s).");
        } catch (Exception e) {
            return TwitchClipsResult.failure(
                    "Could not retrieve Twitch clips. Make sure the backend is running.");
        }
    }

    // ------------------------- DISCONNECT TWITCH -------------------------

    public TwitchActionResult disconnectTwitch(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return TwitchActionResult.failure(
                    "Your StreamForge session is missing."
            );
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/twitch/disconnect"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + sessionToken)
                    .DELETE()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            JsonNode json = response.body().isBlank()
                    ? objectMapper.createObjectNode()
                    : objectMapper.readTree(response.body());

            if (response.statusCode() == 200) {
                return new TwitchActionResult(
                        true,
                        json.path("message").asText(
                                "Twitch account disconnected."
                        )
                );
            }

            return TwitchActionResult.failure(
                    json.path("message").asText(
                            "Unable to disconnect Twitch account."
                    )
            );

        } catch (Exception e) {
            return TwitchActionResult.failure(
                    "Could not disconnect Twitch. "
                            + "Make sure the backend is running."
            );
        }
    }

    // ------------------------- REQUEST RECORDS -------------------------

    private record LoginRequest(
            String email,
            String password
    ) {}

    private record RegistrationRequest(
            String username,
            String email,
            String password
    ) {}

    // ------------------------- RESULT RECORDS -------------------------

    public record LoginResult(
            boolean successful,
            String sessionToken,
            long userId,
            String username,
            String email,
            String expiresAt,
            String message
    ) {
        public static LoginResult failure(String message) {
            return new LoginResult(
                    false, null, 0, null, null, null, message
            );
        }
    }

    public record RegistrationResult(
            boolean successful,
            long userId,
            String username,
            String email,
            String message
    ) {
        public static RegistrationResult failure(String message) {
            return new RegistrationResult(
                    false, 0, null, null, message
            );
        }
    }

    public record StreamHistoryRecord(
            String twitchStreamId,
            String streamTitle,
            String gameName,
            String startedAt,
            String endedAt,
            long durationSeconds,
            int peakViewers,
            int averageViewers,
            int viewerSamples,
            String recordedAt,
            String videoId,
            Integer videoViews,
            String streamSource
    ) {}


    public record ViewerSnapshotRecord(
            String twitchStreamId,
            int viewerCount,
            String capturedAt,
            String streamTitle,
            String gameName
    ) {}

    public record ViewerSnapshotResult(
            boolean successful,
            List<ViewerSnapshotRecord> snapshots,
            String message
    ) {
        public static ViewerSnapshotResult failure(String message) {
            return new ViewerSnapshotResult(false, List.of(), message);
        }
    }

    public record ChatActivityRecord(
            String twitchStreamId,
            String minuteBucket,
            int messageCount
    ) {}

    public record ChatActivityResult(
            boolean successful,
            List<ChatActivityRecord> records,
            String message
    ) {
        public static ChatActivityResult failure(String message) {
            return new ChatActivityResult(false, List.of(), message);
        }
    }

    public record FollowerSnapshotRecord(
            String twitchUserId,
            int followerCount,
            String capturedAt
    ) {}

    public record FollowerSnapshotResult(
            boolean successful,
            List<FollowerSnapshotRecord> snapshots,
            String message
    ) {
        public static FollowerSnapshotResult failure(String message) {
            return new FollowerSnapshotResult(
                    false,
                    List.of(),
                    message
            );
        }
    }

    public record TwitchClipRecord(
            String id,
            String title,
            String url,
            String thumbnailUrl,
            String creatorName,
            String createdAt,
            int viewCount,
            double duration
    ) {}

    public record TwitchClipsResult(
            boolean successful,
            List<TwitchClipRecord> clips,
            String message
    ) {
        public static TwitchClipsResult failure(String message) {
            return new TwitchClipsResult(false, List.of(), message);
        }
    }

    public record VideoSyncResult(boolean successful, int imported, int matchedTrackedStreams, String message) {
        public static VideoSyncResult failure(String message) {
            return new VideoSyncResult(false, 0, 0, message);
        }
    }

    public record StreamHistoryResult(
            boolean successful,
            List<StreamHistoryRecord> records,
            String message
    ) {
        public static StreamHistoryResult failure(String message) {
            return new StreamHistoryResult(false, List.of(), message);
        }
    }

    public record TwitchStatusResult(
            boolean successful,
            boolean connected,
            String username,
            String displayName,
            String message
    ) {
        public static TwitchStatusResult failure(String message) {
            return new TwitchStatusResult(
                    false, false, "", "", message
            );
        }
    }


    public record TwitchLiveResult(
            boolean successful, boolean live, String twitchUserId,
            String username, String displayName, String title,
            String gameName, Integer viewerCount, String startedAt,
            String thumbnailUrl, String language, String message
    ) {
        public static TwitchLiveResult failure(String message) {
            return new TwitchLiveResult(false, false, "", "", "", "", "", null, "", "", "", message);
        }
    }

    public record TwitchProfileResult(
            boolean successful, String twitchUserId, String username,
            String displayName, String profileImageUrl, String description,
            String profileUrl, String message
    ) {
        public static TwitchProfileResult failure(String message) {
            return new TwitchProfileResult(false, "", "", "", "", "", "", message);
        }
    }

    public record TwitchActionResult(
            boolean successful,
            String message
    ) {
        public static TwitchActionResult failure(String message) {
            return new TwitchActionResult(false, message);
        }
    }
}
