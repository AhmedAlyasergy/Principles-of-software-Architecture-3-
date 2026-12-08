package com.nexus.security;

import static org.hamcrest.Matchers.emptyString;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.nexus.persistence.DataStoreUnavailableException;
import com.nexus.pricing.controller.OrderManagementController;
import com.nexus.services.AuthController;
import com.nexus.services.InventoryController;
import com.nexus.services.NotificationController;
import com.nexus.services.RestockSystem;

/**
 * Tactic 2 (ADR-004) - Security scenario from Milestone 1:
 * unauthorized requests (no login, wrong role, other branch, no CSRF token) must be blocked.
 *
 * Runs the real Spring Security filter chain (SecurityConfig) and real controllers.
 * Firestore is replaced by a fake account list, so no key or network is needed.
 */
@WebMvcTest(controllers = {AuthController.class, NotificationController.class,
        InventoryController.class, OrderManagementController.class})
@Import(SecurityConfig.class)
@DisplayName("Security (ADR-004): sessions, roles, branch rule, CSRF, audit")
class SecurityIntegrationTest {

    private static String cairoHash;
    private static String alexHash;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private RestockSystem restockSystem;

    @MockBean
    private SecurityAuditLog audit;

    private final NexusUser m00 = new NexusUser("M00", "x", "Global Manager", "All");
    private final NexusUser m01 = new NexusUser("M01", "x", "Nour Maatouk", "Cairo");

    @BeforeAll
    static void hashPasswords() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        cairoHash = encoder.encode("Cairo@2026");
        alexHash = encoder.encode("Alex@2026");
    }

    @BeforeEach
    void fakeAccounts() {
        // A new object per call, like the real Firestore-backed service.
        when(userDetailsService.loadUserByUsername(anyString())).thenAnswer(call -> {
            String id = call.getArgument(0);
            return switch (id) {
                case "M01" -> new NexusUser("M01", cairoHash, "Nour Maatouk", "Cairo");
                case "M02" -> new NexusUser("M02", alexHash, "Dania Elbakri", "Alexandria");
                default -> throw new UsernameNotFoundException("Unknown manager " + id);
            };
        });
    }

    private MockHttpSession login(String id, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"" + id + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string("OK"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session, "login must create a server-side session");
        return session;
    }

    // ---------------------------------------------------------------- authentication

    @Test
    @DisplayName("No login: API answers 401 UNAUTHENTICATED (and it is audited)")
    void noLogin_401() throws Exception {
        mvc.perform(get("/api/inventory/list"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/orders/all"))
                .andExpect(status().isUnauthorized());

        verify(audit, atLeastOnce()).record(eq("UNAUTHENTICATED"), eq("anonymous"), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Correct id + password: logged in, session shows that manager")
    void login_correctPassword() throws Exception {
        MockHttpSession session = login("m01", "Cairo@2026");

        mvc.perform(get("/api/auth/session").session(session))
                .andExpect(jsonPath("$.id").value("M01"))
                .andExpect(jsonPath("$.name").value("Nour Maatouk"))
                .andExpect(jsonPath("$.section").value("Cairo"))
                .andExpect(jsonPath("$.role").value("BRANCH_MANAGER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        verify(audit).record(eq("LOGIN_SUCCESS"), eq("M01"), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Wrong password: 401 and no session (audited as LOGIN_FAILED)")
    void login_wrongPassword() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"M01\",\"password\":\"guess\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("UNAUTHORIZED"));

        verify(audit).record(eq("LOGIN_FAILED"), eq("M01"), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Only the id (old login) is no longer enough: 401")
    void login_idOnly() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"M01\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Unknown manager id: 401")
    void login_unknownUser() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"M99\",\"password\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Database down during login: 503 (ADR-003), not 'wrong password'")
    void login_databaseDown() throws Exception {
        doThrow(new DataStoreUnavailableException("load manager M01", 2500, null))
                .when(userDetailsService).loadUserByUsername(anyString());

        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"M01\",\"password\":\"Cairo@2026\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DATA_STORE_UNAVAILABLE"));
    }

    // ---------------------------------------------------------------- independent sessions

    @Test
    @DisplayName("Two browsers: M01 and M02 keep their own sessions (old bug: last login won)")
    void twoUsers_independentSessions() throws Exception {
        MockHttpSession nour = login("M01", "Cairo@2026");
        MockHttpSession dania = login("M02", "Alex@2026");

        assertNotEquals(nour.getId(), dania.getId());
        mvc.perform(get("/api/auth/session").session(nour))
                .andExpect(jsonPath("$.id").value("M01"))
                .andExpect(jsonPath("$.section").value("Cairo"));
        mvc.perform(get("/api/auth/session").session(dania))
                .andExpect(jsonPath("$.id").value("M02"))
                .andExpect(jsonPath("$.section").value("Alexandria"));
    }

    @Test
    @DisplayName("Not logged in: /api/auth/session returns an empty body")
    void sessionWhenAnonymous() throws Exception {
        mvc.perform(get("/api/auth/session"))
                .andExpect(status().isOk())
                .andExpect(content().string(emptyString()));
    }

    @Test
    @DisplayName("Logout ends the session")
    void logout() throws Exception {
        MockHttpSession session = login("M01", "Cairo@2026");

        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("LOGGED_OUT"));

        assertTrue(session.isInvalid());
        verify(audit).record(eq("LOGOUT"), eq("M01"), anyString(), anyString(), anyString());
    }

    // ---------------------------------------------------------------- authorization

    @Test
    @DisplayName("Logged-in manager can use normal APIs (orders)")
    void loggedIn_canUseOrders() throws Exception {
        mvc.perform(get("/api/orders/all").with(user(m01)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Branch manager calling the M00-only 'contact supplier': 403")
    void branchManager_contactSupplier_403() throws Exception {
        mvc.perform(post("/api/contact-supplier").param("item", "iPhone 15 Pro").with(user(m01)).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        verify(restockSystem, never()).logEvent(anyString(), anyString(), anyString(), anyString(), anyString());
        verify(audit).record(eq("ACCESS_DENIED"), eq("M01"), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("M00 calling 'contact supplier': allowed")
    void globalManager_contactSupplier_200() throws Exception {
        mvc.perform(post("/api/contact-supplier").param("item", "iPhone 15 Pro").with(user(m00)).with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("M00 is receive-only: requesting restock is 403")
    void globalManager_requestRestock_403() throws Exception {
        mvc.perform(post("/api/request-restock").param("branch", "Cairo").param("item", "iPhone 15 Pro")
                        .with(user(m00)).with(csrf()))
                .andExpect(status().isForbidden());
        verify(restockSystem, never()).requestRestock(anyString(), anyString());
    }

    @Test
    @DisplayName("Cairo manager requesting restock for Alexandria: 403, nothing changed")
    void branchManager_otherBranch_403() throws Exception {
        mvc.perform(post("/api/request-restock").param("branch", "Alexandria").param("item", "iPhone 15 Pro")
                        .with(user(m01)).with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        verify(restockSystem, never()).requestRestock(anyString(), anyString());
    }

    @Test
    @DisplayName("Cairo manager requesting restock for Cairo: allowed")
    void branchManager_ownBranch_200() throws Exception {
        mvc.perform(post("/api/request-restock").param("branch", "Cairo").param("item", "iPhone 15 Pro")
                        .with(user(m01)).with(csrf()))
                .andExpect(status().isOk());

        verify(restockSystem).requestRestock("Cairo", "iPhone 15 Pro");
    }

    // ---------------------------------------------------------------- CSRF

    @Test
    @DisplayName("POST without CSRF token is refused even when logged in: 403 CSRF_TOKEN_INVALID")
    void postWithoutCsrf_403() throws Exception {
        mvc.perform(post("/api/contact-supplier").param("item", "iPhone 15 Pro").with(user(m00)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
    }
    // The XSRF-TOKEN cookie check lives in SecurityCsrfCookieTest: spring-security-test's csrf()
    // helper (used above) replaces the CSRF repository in this shared test context.
}
