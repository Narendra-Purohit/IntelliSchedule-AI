package com.intellischedule.auth_service.controller;

import com.intellischedule.auth_service.entity.User;
import com.intellischedule.auth_service.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<User> register(@Valid @RequestBody RegisterRequest request) {
        User user = authService.register(
                request.username(),
                request.email(),
                request.password(),
                null
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @PostMapping("/admin/users")
    public ResponseEntity<User> createUserByAdmin(@Valid @RequestBody AdminCreateUserRequest request) {
        User user = authService.createUserWithRole(
                request.username(),
                request.email(),
                request.password(),
                request.role()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        String token = authService.login(request.username(), request.password());
        return ResponseEntity.ok(new LoginResponse(token));
    }

    @GetMapping("/me")
    public ResponseEntity<User> currentUser(Authentication authentication) {
        User user = authService.getCurrentUser(authentication.getName());
        return ResponseEntity.ok(user);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        AuthService.ResetRequestResult result = authService.requestPasswordReset(request.email());
        String msg = result.emailSent()
                ? "Reset code sent to your email (valid 15 min)."
                : "Reset code generated (SMTP not configured — dev mode).";
        return ResponseEntity.ok(new ForgotPasswordResponse(msg, result.devToken()));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok(new MessageResponse("Password reset successfully. Please sign in."));
    }

    @GetMapping("/google-config")
    public ResponseEntity<GoogleConfigResponse> googleConfig() {
        String clientId = authService.getGoogleClientId();
        return ResponseEntity.ok(new GoogleConfigResponse(!clientId.isEmpty(), clientId));
    }

    @PostMapping("/google")
    public ResponseEntity<LoginResponse> googleLogin(@Valid @RequestBody GoogleLoginRequest request) {
        String token = authService.loginWithGoogle(request.idToken());
        return ResponseEntity.ok(new LoginResponse(token));
    }

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, max = 100) String password
    ) {}

    public record AdminCreateUserRequest(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotBlank String role
    ) {}

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {}

    public record ForgotPasswordRequest(@NotBlank @Email String email) {}

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 6, max = 100) String newPassword
    ) {}

    public record GoogleLoginRequest(@NotBlank String idToken) {}

    public record LoginResponse(String token) {}

    public record ForgotPasswordResponse(String message, String resetToken) {}

    public record MessageResponse(String message) {}

    public record GoogleConfigResponse(boolean enabled, String clientId) {}
}
