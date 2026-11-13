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
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        this.objectMapper = new ObjectMapper();
    }

    // ----------------------------- LOGIN -----------------------------

    public LoginResult login(String email, String password) {
        try {
            String requestBody = objectMapper.writeValueAsString(
                    new LoginRequest(email, password)
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/auth/login"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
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

            String message = json.path("message")
                    .asText("Unable to log in.");

            return LoginResult.failure(message);

        } catch (Exception exception) {
            return LoginResult.failure(
                    "Could not connect to StreamForge backend. "
                            + "Make sure the backend is running."
            );
        }
    }

    // -------------------------- REGISTRATION -------------------------

    public RegistrationResult register(
            String username,
            String email,
            String password
    ) {
        try {
            String requestBody = objectMapper.writeValueAsString(
                    new RegistrationRequest(username, email, password)
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/auth/register"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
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

            String message = json.path("message")
                    .asText("Unable to create your account.");

            return RegistrationResult.failure(message);

        } catch (Exception exception) {
            return RegistrationResult.failure(
                    "Could not connect to StreamForge backend. "
                            + "Make sure the backend is running."
            );
        }
    }

    // ---------------------- SESSION VERIFICATION ---------------------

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

        } catch (Exception exception) {
            return false;
        }
    }

    // ----------------------------- LOGOUT ----------------------------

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

        } catch (Exception exception) {
            return false;
        }
    }

    // -------------------------- REQUEST RECORDS ----------------------

    private record LoginRequest(
            String email,
            String password
    ) {}

    private record RegistrationRequest(
            String username,
            String email,
            String password
    ) {}

    // ------------------------- RESULT RECORDS ------------------------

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
}
