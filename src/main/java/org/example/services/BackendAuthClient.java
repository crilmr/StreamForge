
package org.example.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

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

    public record TwitchActionResult(
            boolean successful,
            String message
    ) {
        public static TwitchActionResult failure(String message) {
            return new TwitchActionResult(false, message);
        }
    }
}
