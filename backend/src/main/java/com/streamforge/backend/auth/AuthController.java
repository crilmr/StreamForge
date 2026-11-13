package com.streamforge.backend.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final BackendAuthService authService;
    private final AuthSessionService sessionService;

    public AuthController(
            BackendAuthService authService,
            AuthSessionService sessionService
    ) {
        this.authService = authService;
        this.sessionService = sessionService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest request
    ) {
        var authenticatedUser = authService.authenticate(
                request.email(),
                request.password()
        );

        if (authenticatedUser.isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse(
                            "Invalid email or password."
                    ));
        }

        var user = authenticatedUser.get();
        var session = sessionService.createSession(user.id());

        return ResponseEntity.ok(
                new LoginResponse(
                        session.token(),
                        session.expiresAt().toString(),
                        user.id(),
                        user.username(),
                        user.email()
                )
        );
    }

    @GetMapping("/session")
    public ResponseEntity<?> verifySession(
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {
        String token = extractToken(authorization);

        if (token == null) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Missing session token."));
        }

        var userId = sessionService.getUserIdFromToken(token);

        if (userId.isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Session expired or invalid."));
        }

        return ResponseEntity.ok(
                new SessionResponse(userId.get(), true)
        );
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {
        String token = extractToken(authorization);

        if (token == null) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Missing session token."));
        }

        sessionService.revokeSession(token);

        return ResponseEntity.ok(
                new MessageResponse("Successfully signed out.")
        );
    }

    private String extractToken(String authorization) {
        if (authorization == null ||
                !authorization.startsWith("Bearer ")) {
            return null;
        }

        return authorization.substring(7).trim();
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record LoginResponse(
            String sessionToken,
            String expiresAt,
            long userId,
            String username,
            String email
    ) {}

    public record SessionResponse(
            long userId,
            boolean authenticated
    ) {}

    public record ErrorResponse(String message) {}

    public record MessageResponse(String message) {}
}
