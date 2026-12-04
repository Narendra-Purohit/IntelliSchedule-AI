package com.intellischedule.gateway;

import org.springframework.context.annotation.Configuration;

/**
 * CORS is configured centrally inside {@link SecurityConfig#corsConfigurationSource()}
 * to ensure preflight OPTIONS requests are handled cleanly before JWT authentication.
 */
@Configuration
public class CorsConfig {
}
