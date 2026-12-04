package com.intellischedule.auth_service.config;

import com.intellischedule.auth_service.service.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapRunner implements CommandLineRunner {

    private final AuthService authService;

    @Value("${app.bootstrap.admin.username:}")
    private String adminUsername;

    @Value("${app.bootstrap.admin.email:}")
    private String adminEmail;

    @Value("${app.bootstrap.admin.password:}")
    private String adminPassword;

    public AdminBootstrapRunner(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void run(String... args) {
        authService.bootstrapAdminIfMissing(adminUsername, adminEmail, adminPassword);
    }
}
