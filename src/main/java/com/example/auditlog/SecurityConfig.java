
package com.example.auditlog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Value("${audit.security.read.username}")
    private String readUsername;

    @Value("${audit.security.read.password}")
    private String readPassword;

    @Value("${audit.security.admin.username}")
    private String adminUsername;

    @Value("${audit.security.admin.password}")
    private String adminPassword;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth

                // Read-only endpoints
                .requestMatchers(
                    HttpMethod.GET,
                    "/audit",
                    "/audit/verify",
                    "/audit/compliance/access-report"
                ).hasAnyRole("AUDIT_READ", "AUDIT_ADMIN")

                // All other audit operations require ADMIN
                .requestMatchers("/audit/**")
                    .hasRole("AUDIT_ADMIN")

                // Deny all other endpoints
                .anyRequest().denyAll()
            )
            .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(
            PasswordEncoder passwordEncoder) {

        if (readUsername == null || readUsername.isBlank()
                || readPassword == null || readPassword.isBlank()
                || adminUsername == null || adminUsername.isBlank()
                || adminPassword == null || adminPassword.isBlank()) {

            throw new IllegalStateException(
                "Both audit read and admin credentials must be configured."
            );
        }

        // READ and ADMIN usernames must be different
        if (readUsername.equalsIgnoreCase(adminUsername)) {
            throw new IllegalStateException(
                "READ and ADMIN usernames must be different."
            );
        }

        // Both passwords must contain at least 12 characters
        if (readPassword.length() < 12 || adminPassword.length() < 12) {
            throw new IllegalStateException(
                "Both audit passwords must contain at least 12 characters."
            );
        }

        // READ and ADMIN passwords must be different
        if (readPassword.equals(adminPassword)) {
            throw new IllegalStateException(
                "READ and ADMIN passwords must be different."
            );
        }

        UserDetails readUser = User.builder()
            .username(readUsername)
            .password(passwordEncoder.encode(readPassword))
            .roles("AUDIT_READ")
            .build();

        UserDetails adminUser = User.builder()
            .username(adminUsername)
            .password(passwordEncoder.encode(adminPassword))
            .roles("AUDIT_READ", "AUDIT_ADMIN")
            .build();

        return new InMemoryUserDetailsManager(
            readUser,
            adminUser
        );
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
