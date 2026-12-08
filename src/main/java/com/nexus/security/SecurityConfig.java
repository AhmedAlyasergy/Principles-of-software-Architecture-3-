package com.nexus.security;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Tactic 2 (ADR-004): authentication and authorization with Spring Security.
 *
 * - Authenticate: manager id + password, checked against a BCrypt hash in Firestore.
 * - Server-side sessions: each browser gets its own session (JSESSIONID cookie, HttpOnly,
 *   SameSite=Lax, 30 min idle timeout - see application.properties). No shared global state.
 * - Authorize:
 *     /api/auth/login, /api/auth/session, /api/auth/csrf   open
 *     /api/contact-supplier                                M00 only (GLOBAL_MANAGER)
 *     /api/request-restock                                 branch managers only, own branch
 *                                                          (branch checked in NotificationController)
 *     every other /api/**                                  any logged-in manager
 *     static pages (html, css, images)                     open; they hold no data
 * - CSRF protection for every POST: token in the XSRF-TOKEN cookie, sent back in the
 *   X-XSRF-TOKEN header (nexus-api.js does this for the web pages).
 * - Limit exposure: 401 / 403 answers are JSON with a code, never a stack trace.
 * - Audit trail: every login, logout, 401 and 403 is recorded (SecurityAuditLog).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   SecurityContextRepository securityContextRepository,
                                                   SecurityAuditLog audit) throws Exception {
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookiePath("/");

        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/login", "/api/auth/session", "/api/auth/current", "/api/auth/csrf")
                    .permitAll()
                .requestMatchers("/api/contact-supplier").hasRole(NexusUser.ROLE_GLOBAL)
                .requestMatchers("/api/request-restock").hasRole(NexusUser.ROLE_BRANCH)
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            .securityContext(context -> context.securityContextRepository(securityContextRepository))
            .sessionManagement(session -> session.sessionFixation().changeSessionId())
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfRepository)
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .addLogoutHandler((request, response, authentication) -> audit.record("LOGOUT",
                        authentication == null ? "anonymous" : authentication.getName(),
                        request.getMethod(), request.getRequestURI(), "session ended"))
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .logoutSuccessHandler((request, response, authentication) ->
                        writeJson(response, HttpServletResponse.SC_OK, "LOGGED_OUT", "Session ended.")))
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, ex) -> {
                    audit.record("UNAUTHENTICATED", "anonymous", request.getMethod(), request.getRequestURI(),
                            "no valid session");
                    writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHENTICATED",
                            "Please log in first.");
                })
                .accessDeniedHandler((request, response, ex) -> {
                    boolean csrf = ex instanceof CsrfException;
                    audit.record("ACCESS_DENIED", CurrentUser.idOrAnonymous(), request.getMethod(),
                            request.getRequestURI(), csrf ? "missing or invalid CSRF token" : ex.getMessage());
                    writeJson(response, HttpServletResponse.SC_FORBIDDEN,
                            csrf ? "CSRF_TOKEN_INVALID" : "FORBIDDEN",
                            csrf ? "Missing or invalid CSRF token." : "You are not allowed to do this.");
                }));

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityAuditLog securityAuditLog() {
        return new SecurityAuditLog();
    }

    static void writeJson(HttpServletResponse response, int status, String code, String message) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", code);
        body.put("message", message);
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(JSON.writeValueAsString(body));
    }
}
