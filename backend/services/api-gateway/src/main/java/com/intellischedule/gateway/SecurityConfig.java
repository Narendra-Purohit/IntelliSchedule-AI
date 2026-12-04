package com.intellischedule.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {

    private final JwtGatewayFilter jwtGatewayFilter;

    public SecurityConfig(JwtGatewayFilter jwtGatewayFilter) {
        this.jwtGatewayFilter = jwtGatewayFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/api/v1/auth/login",
                                "/api/v1/auth/register",
                                "/api/v1/auth/forgot-password",
                                "/api/v1/auth/reset-password",
                                "/api/v1/auth/google",
                                "/api/v1/auth/google-config",
                                "/actuator/health",
                                "/actuator/info"
                        ).permitAll()
                        .requestMatchers("/api/v1/auth/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/timetables/generate", "/api/v1/academic/**", "/api/v1/documents/**", "/api/v1/webhooks/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/programs/**", "/api/v1/semesters/**", "/api/v1/sections/**", "/api/v1/subjects/**", "/api/v1/faculty/**", "/api/v1/rooms/**", "/api/v1/time-slots/**", "/api/v1/subject-allocations/**", "/api/v1/faculty-allocations/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/programs/**", "/api/v1/semesters/**", "/api/v1/sections/**", "/api/v1/subjects/**", "/api/v1/faculty/**", "/api/v1/rooms/**", "/api/v1/time-slots/**", "/api/v1/subject-allocations/**", "/api/v1/faculty-allocations/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/programs/**", "/api/v1/semesters/**", "/api/v1/sections/**", "/api/v1/subjects/**", "/api/v1/faculty/**", "/api/v1/rooms/**", "/api/v1/time-slots/**", "/api/v1/subject-allocations/**", "/api/v1/faculty-allocations/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/timetables/swap").hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/timetables/**").hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/timetables/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtGatewayFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of(
                "http://localhost:*",
                "http://127.0.0.1:*"
        ));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
