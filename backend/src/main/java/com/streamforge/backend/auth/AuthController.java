package com.streamforge.backend.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final BackendAuthService authService;
    private final AuthSessionService sessionService;
    private final AuthRegistrationService registrationService;

    public AuthController(
            BackendAuthService authService,
            AuthSessionService sessionService,
            AuthRegistrationService registrationService
    ) {
        this.authService = authService;
        this.sessionService = sessionService;
        this.registrationService = registrationService;
    }

    // ------------------------- REGISTRATION -------------------------

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody RegistrationRequest request
    ) {
        try {
            var user = registrationService.register(
                    request.username(),
                    request.email(),
                    request.password()
            );

            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(new RegistrationResponse(
                            user.id(),
                            user.username(),
                            user.email(),
                            "Account created successfully."
                    ));

        } catch (IllegalArgumentException ex) {
            return ResponseEntity
                    .badRequest()
                    .body(new ErrorResponse(ex.getMessage()));

        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(new ErrorResponse(
                            "That username or email is already registered."
                    ));
        }
    }

    // ----------------------------- LOGIN -----------------------------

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

    // ----------------------- SESSION VERIFICATION --------------------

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

    // ----------------------------- LOGOUT ----------------------------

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

    // ------------------------- HELPER METHODS ------------------------

    private String extractToken(String authorization) {
        if (authorization == null ||
                !authorization.startsWith("Bearer ")) {
            return null;
        }

        return authorization.substring(7).trim();
    }

    // ------------------------- REQUEST RECORDS -----------------------

    public record RegistrationRequest(
            @NotBlank
            @Size(max = 50)
            String username,

            @NotBlank
            @Email
            @Size(max = 255)
            String email,

            @NotBlank
            @Size(min = 8)
            String password
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    // ------------------------- RESPONSE RECORDS ----------------------

    public record RegistrationResponse(
            long userId,
            String username,
            String email,
            String message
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
