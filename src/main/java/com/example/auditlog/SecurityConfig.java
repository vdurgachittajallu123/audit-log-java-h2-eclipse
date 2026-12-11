
package com.example.auditlog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
                .requestMatchers(
                    org.springframework.http.HttpMethod.GET,
                    "/audit",
                    "/audit/verify",
                    "/audit/compliance/access-report"
                ).hasAnyRole("AUDIT_READ", "AUDIT_ADMIN")
                .requestMatchers("/audit/**").hasRole("AUDIT_ADMIN")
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

        return new InMemoryUserDetailsManager(readUser, adminUser);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
