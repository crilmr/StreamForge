package com.streamforge.backend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
public class TwitchController {

    @Value("${twitch.client-id}")
    private String clientId;

    @Value("${twitch.client-secret}")
    private String clientSecret;

    @Value("${twitch.redirect-uri}")
    private String redirectUri;

    @Value("${twitch.auth-url}")
    private String authUrl;

    @Value("${twitch.api-url}")
    private String apiUrl;

    private final RestClient restClient = RestClient.create();

    // Temporarily stores OAuth states to protect against CSRF.
    private final Map<String, Instant> pendingStates =
            new ConcurrentHashMap<>();

    @GetMapping("/api/twitch/connect")
    public ResponseEntity<Void> connectTwitch() {

        String state = UUID.randomUUID().toString();

        pendingStates.put(state, Instant.now());

        String authorizationUrl = UriComponentsBuilder
                .fromUriString(authUrl + "/authorize")
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", "")
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();

        return ResponseEntity.status(302)
                .header("Location", authorizationUrl)
                .build();
    }

    @GetMapping("/api/twitch/callback")
    public ResponseEntity<String> twitchCallback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {

        if (error != null) {
            return ResponseEntity.badRequest()
                    .body("Twitch authorization was declined.");
        }

        if (code == null || state == null) {
            return ResponseEntity.badRequest()
                    .body("Missing Twitch authorization information.");
        }

        Instant createdAt = pendingStates.remove(state);

        if (createdAt == null ||
                createdAt.isBefore(Instant.now().minusSeconds(600))) {

            return ResponseEntity.badRequest()
                    .body("Invalid or expired authorization state.");
        }

        try {
            MultiValueMap<String, String> form =
                    new LinkedMultiValueMap<>();

            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);
            form.add("code", code);
            form.add("grant_type", "authorization_code");
            form.add("redirect_uri", redirectUri);

            Map tokenResponse = restClient.post()
                    .uri(authUrl + "/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);

            if (tokenResponse == null ||
                    !tokenResponse.containsKey("access_token")) {

                return ResponseEntity.internalServerError()
                        .body("Twitch did not return an access token.");
            }

            String accessToken =
                    tokenResponse.get("access_token").toString();

            Map userResponse = restClient.get()
                    .uri(apiUrl + "/users")
                    .header("Client-Id", clientId)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(Map.class);

            if (userResponse == null ||
                    !(userResponse.get("data") instanceof java.util.List<?> users) ||
                    users.isEmpty()) {

                return ResponseEntity.internalServerError()
                        .body("Could not retrieve your Twitch profile.");
            }

            Map<?, ?> twitchUser = (Map<?, ?>) users.get(0);

            String username = twitchUser.get("login").toString();
            String displayName = twitchUser.get("display_name").toString();

            // Never print or return the access token to the browser.
            return ResponseEntity.ok(
                    "Twitch successfully connected! Welcome, "
                            + displayName + " (@" + username + ")."
            );

        } catch (Exception exception) {

            System.err.println(
                    "Twitch connection failed: "
                            + exception.getClass().getSimpleName()
            );

            return ResponseEntity.internalServerError()
                    .body("Unable to complete Twitch connection. Check the backend logs.");
        }
    }
}
