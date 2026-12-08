package com.nexus.services;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexus.persistence.DataStoreUnavailableException;
import com.nexus.security.CurrentUser;
import com.nexus.security.NexusUser;
import com.nexus.security.SecurityAuditLog;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Login / session endpoints (ADR-004, Tactic 2).
 *
 * Before: login only checked that the manager id existed and stored it in ONE global
 * SessionManager, so the last login became the manager for every browser.
 * Now: id + password are checked (BCrypt hash in Firestore) and the manager is stored in
 * that browser's own server-side session. Logout is POST /api/auth/logout (SecurityConfig).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** Login request body: {"id": "M01", "password": "..."} */
    public record LoginRequest(String id, String password) {
    }

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SecurityAuditLog audit;

    public AuthController(AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          SecurityAuditLog audit) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.audit = audit;
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@RequestBody LoginRequest body,
                                        HttpServletRequest request, HttpServletResponse response) {
        String managerId = body == null || body.id() == null ? "" : body.id().trim().toUpperCase();
        String password = body == null || body.password() == null ? "" : body.password();
        if (managerId.isEmpty() || password.isEmpty()) {
            audit.record("LOGIN_FAILED", managerId.isEmpty() ? "anonymous" : managerId,
                    request.getMethod(), request.getRequestURI(), "missing id or password");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("UNAUTHORIZED");
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(managerId, password));
        } catch (InternalAuthenticationServiceException e) {
            if (e.getCause() instanceof DataStoreUnavailableException outage) {
                throw outage; // ADR-003: answered as 503 by ApiErrorHandler
            }
            throw e;
        } catch (AuthenticationException e) {
            audit.record("LOGIN_FAILED", managerId, request.getMethod(), request.getRequestURI(),
                    "wrong id or password");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("UNAUTHORIZED");
        }

        // Session fixation protection: give the session a new id on login.
        request.getSession(true);
        request.changeSessionId();

        // Store the manager in THIS browser's session only.
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        audit.record("LOGIN_SUCCESS", managerId, request.getMethod(), request.getRequestURI(),
                "role " + ((NexusUser) authentication.getPrincipal()).getRole());
        return ResponseEntity.ok("OK");
    }

    /** The manager of THIS browser's session, or an empty body when not logged in. */
    @GetMapping({"/session", "/current"})
    public Map<String, Object> getSession() {
        return CurrentUser.get().map(user -> {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("id", user.getId());
            body.put("name", user.getDisplayName());
            body.put("section", user.getSection());
            body.put("role", user.getRole());
            return body;
        }).orElse(null);
    }

    /** Gives API clients (e.g. Postman) the CSRF token; browsers also get it as the XSRF-TOKEN cookie. */
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }
}
