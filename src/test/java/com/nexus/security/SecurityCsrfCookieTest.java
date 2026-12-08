package com.nexus.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import com.nexus.services.AuthController;
import com.nexus.services.RestockSystem;

/**
 * Checks the real CSRF setup used by the web pages and Postman: the token is handed out in the
 * XSRF-TOKEN cookie and must come back in the X-XSRF-TOKEN header.
 *
 * Kept in its own class (own Spring context) on purpose: spring-security-test's csrf() helper,
 * used in SecurityIntegrationTest, swaps the CSRF repository of the context it runs in.
 */
@WebMvcTest(controllers = AuthController.class)
@Import(SecurityConfig.class)
@DisplayName("Security (ADR-004): CSRF token is issued as XSRF-TOKEN cookie")
class SecurityCsrfCookieTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private RestockSystem restockSystem;

    @MockBean
    private SecurityAuditLog audit;

    @Test
    @DisplayName("GET /api/auth/csrf: header name X-XSRF-TOKEN and the XSRF-TOKEN cookie is set")
    void csrfCookieIsIssued() throws Exception {
        mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false));
    }
}
