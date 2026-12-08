package com.nexus.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexus.persistence.DataStoreUnavailableException;

/**
 * Checks that any controller whose Firestore call fails answers HTTP 503 with the
 * DATA_STORE_UNAVAILABLE error body (ADR-003 + ADR-005), instead of 500, -1 or a fake "OK".
 */
@DisplayName("ApiErrorHandler: database outage -> HTTP 503 (ADR-003/005)")
class ApiErrorHandlerTest {

    /** Stands in for any controller whose database call failed. */
    @RestController
    static class FailingController {
        @GetMapping("/test/failing")
        public String failing() {
            throw new DataStoreUnavailableException("list inventory", 1503, null);
        }
    }

    @Test
    @DisplayName("DataStoreUnavailableException -> 503 with code, message and operation")
    void returns503() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new FailingController())
                .setControllerAdvice(new ApiErrorHandler())
                .build();

        mvc.perform(get("/test/failing"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DATA_STORE_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("Database unreachable, please try again."))
                .andExpect(jsonPath("$.operation").value("list inventory"))
                .andExpect(jsonPath("$.elapsedMs").value(1503));
    }
}
