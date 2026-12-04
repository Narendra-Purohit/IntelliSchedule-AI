package com.intellischedule.auth_service.service;

import com.intellischedule.auth_service.entity.User;
import com.intellischedule.auth_service.repository.UserRepository;
import com.intellischedule.auth_service.security.JwtService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    private static final Set<String> ALLOWED_ROLES = Set.of("STUDENT", "FACULTY", "ADMIN");
    private static final long RESET_TTL_SECONDS = 900; // 15 minutes

    public record ResetRequestResult(boolean emailSent, String devToken) {}

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String googleClientId;
    private final String smtpHost;
    private final String smtpFrom;
    private final JavaMailSender mailSender;
    private final RestClient restClient = RestClient.create();

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${GOOGLE_CLIENT_ID:}") String googleClientId,
            @Value("${SMTP_HOST:}") String smtpHost,
            @Value("${SMTP_FROM:${SMTP_USERNAME:noreply@intellischedule.local}}") String smtpFrom
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.googleClientId = googleClientId != null ? googleClientId.trim() : "";
        this.smtpHost = smtpHost != null ? smtpHost.trim() : "";
        this.smtpFrom = smtpFrom != null && !smtpFrom.isBlank() ? smtpFrom.trim() : "noreply@intellischedule.local";
    }

    /** Public self-registration always assigns STUDENT role to prevent privilege escalation. */
    public User register(String username, String email, String password, String ignoredRole) {
        return createUserWithRole(username, email, password, "STUDENT");
    }

    public User createUserWithRole(String username, String email, String password, String role) {
        if (userRepository.existsByUsername(username)) {
            throw new IllegalStateException("Username already exists");
        }
        if (userRepository.existsByEmail(email)) {
            throw new IllegalStateException("Email already exists");
        }

        String normalizedRole = (role == null || role.isBlank()) ? "STUDENT" : role.trim().toUpperCase();
        if (!ALLOWED_ROLES.contains(normalizedRole)) {
            throw new IllegalArgumentException("Invalid role. Allowed roles: " + ALLOWED_ROLES);
        }

        User user = new User();
        user.setUsername(username.trim());
        user.setEmail(email.trim());
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(normalizedRole);

        return userRepository.save(user);
    }

    public String login(String username, String password) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        return jwtService.generateToken(user);
    }

    public User getCurrentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    public void bootstrapAdminIfMissing(String username, String email, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return;
        }
        if (!userRepository.existsByUsername(username)) {
            createUserWithRole(username, email, password, "ADMIN");
        }
    }

    public ResetRequestResult requestPasswordReset(String email) {
        User user = userRepository.findByEmail(email.trim())
                .orElseThrow(() -> new IllegalArgumentException("No account found for email: " + email));
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        user.setResetToken(token);
        user.setResetTokenExpiresAt(Instant.now().plusSeconds(RESET_TTL_SECONDS));
        userRepository.save(user);

        if (!smtpHost.isEmpty() && mailSender != null) {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(smtpFrom);
            msg.setTo(user.getEmail());
            msg.setSubject("IntelliSchedule-AI Password Reset Code");
            msg.setText("Your password reset code is: " + token + "\n\nThis code expires in 15 minutes.");
            mailSender.send(msg);
            return new ResetRequestResult(true, null);
        }
        return new ResetRequestResult(false, token);
    }

    public void resetPassword(String token, String newPassword) {
        String normalized = token != null ? token.trim().toUpperCase() : "";
        User user = userRepository.findByResetToken(normalized)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset token"));
        if (user.getResetTokenExpiresAt() == null || user.getResetTokenExpiresAt().isBefore(Instant.now())) {
            user.setResetToken(null);
            user.setResetTokenExpiresAt(null);
            userRepository.save(user);
            throw new IllegalArgumentException("Invalid or expired reset token");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setResetToken(null);
        user.setResetTokenExpiresAt(null);
        userRepository.save(user);
    }

    public String getGoogleClientId() {
        return googleClientId;
    }

    public String loginWithGoogle(String idToken) {
        if (googleClientId.isEmpty()) {
            throw new IllegalStateException("Google Sign-In is not configured. Set GOOGLE_CLIENT_ID in .env.");
        }
        try {
            String url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + URLEncoder.encode(idToken, StandardCharsets.UTF_8);
            @SuppressWarnings("unchecked")
            Map<String, Object> json = restClient.get().uri(url).retrieve().body(Map.class);
            if (json == null) {
                throw new IllegalArgumentException("Invalid Google ID token");
            }
            String aud = String.valueOf(json.getOrDefault("aud", ""));
            String email = String.valueOf(json.getOrDefault("email", ""));
            boolean verified = "true".equalsIgnoreCase(String.valueOf(json.getOrDefault("email_verified", "false")));
            if (!googleClientId.equals(aud) || email.isBlank() || !verified) {
                throw new IllegalArgumentException("Google token verification failed");
            }

            User user = userRepository.findByEmail(email).orElseGet(() -> {
                String base = email.split("@")[0].replaceAll("[^a-zA-Z0-9_]", "");
                if (base.length() < 3) base = "user_" + base;
                String candidate = base;
                while (userRepository.existsByUsername(candidate)) {
                    candidate = base + "_" + UUID.randomUUID().toString().substring(0, 4);
                }
                return createUserWithRole(candidate, email, UUID.randomUUID().toString(), "STUDENT");
            });
            return jwtService.generateToken(user);
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to verify Google token: " + e.getMessage());
        }
    }
}
