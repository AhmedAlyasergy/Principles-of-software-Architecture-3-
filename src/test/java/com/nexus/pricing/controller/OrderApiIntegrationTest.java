package com.nexus.pricing.controller;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.jayway.jsonpath.JsonPath;

/**
 * Integration test for the Order REST API.
 *
 * Sends real HTTP requests (through MockMvc) with JSON bodies and checks the JSON responses.
 * It covers every layer of the order flow:
 *   REST controller -> OrderController -> OrderFactory / strategy -> Order -> JSON.
 *
 * It does not start the full app, so it needs no Firebase key or network.
 */
@DisplayName("Order REST API: create -> checkout / cancel (integration)")
class OrderApiIntegrationTest {

    private static final String TWO_ITEMS_AT_100 = """
            [ { "product": { "id": "P1", "name": "Test Product", "price": 100.0 },
                "quantity": 2 } ]
            """;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        // A fresh controller per test, so in-memory orders do not leak between tests.
        mvc = MockMvcBuilders.standaloneSetup(new OrderManagementController()).build();
    }

    private int createNormalOrder() throws Exception {
        MvcResult result = mvc.perform(post("/api/orders/create")
                        .param("type", "NORMAL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TWO_ITEMS_AT_100))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.orderId");
    }

    @Test
    @DisplayName("POST /create returns the new order as JSON")
    void createOrder() throws Exception {
        mvc.perform(post("/api/orders/create")
                        .param("type", "NORMAL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TWO_ITEMS_AT_100))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(1))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.type").value("NORMAL"))
                .andExpect(jsonPath("$.pricingStrategyName").value("NormalPricing"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].subtotal", closeTo(200.0, 0.001)))
                .andExpect(jsonPath("$.estimatedTotal", closeTo(228.0, 0.001)))
                // the raw strategy object must not be serialized (caused HTTP 500 before fix 7da3337)
                .andExpect(jsonPath("$.pricingStrategy").doesNotExist());
    }

    @Test
    @DisplayName("Full flow: create -> list -> checkout -> history")
    void createThenCheckout() throws Exception {
        int id = createNormalOrder();

        mvc.perform(get("/api/orders/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].orderId", hasItem(id)));

        mvc.perform(post("/api/orders/{id}/checkout", id))
                .andExpect(status().isOk())
                .andExpect(r -> assertEquals(228.0,
                        Double.parseDouble(r.getResponse().getContentAsString()), 0.001));

        mvc.perform(get("/api/orders/all"))
                .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(get("/api/orders/history"))
                .andExpect(jsonPath("$[0].orderId").value(id))
                .andExpect(jsonPath("$[0].status").value("CHECKED_OUT"));
    }

    @Test
    @DisplayName("Full flow: create -> cancel -> history shows CANCELLED")
    void createThenCancel() throws Exception {
        int id = createNormalOrder();

        mvc.perform(post("/api/orders/{id}/cancel", id))
                .andExpect(status().isOk());

        mvc.perform(get("/api/orders/history"))
                .andExpect(jsonPath("$[0].status").value("CANCELLED"));
    }

    @Test
    @DisplayName("Checking out the same order twice returns 404 with an error message")
    void checkoutTwice() throws Exception {
        int id = createNormalOrder();
        mvc.perform(post("/api/orders/{id}/checkout", id)).andExpect(status().isOk());

        mvc.perform(post("/api/orders/{id}/checkout", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", containsString("does not exist")));
    }

    @Test
    @DisplayName("Unknown order returns 404 with an error message (ADR-005)")
    void unknownOrder() throws Exception {
        mvc.perform(post("/api/orders/999/checkout"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());

        mvc.perform(post("/api/orders/999/cancel"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Bulk order of 10 items gets the 10% bulk discount")
    void bulkOrder() throws Exception {
        String tenItems = """
                [ { "product": { "id": "P1", "name": "Test Product", "price": 100.0 },
                    "quantity": 10 } ]
                """;
        mvc.perform(post("/api/orders/create")
                        .param("type", "BULK")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tenItems))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("BULK"))
                .andExpect(jsonPath("$.estimatedTotal", closeTo(1026.0, 0.001)));
    }

    @Test
    @DisplayName("Invalid order type is rejected with a 4xx client error")
    void invalidType() throws Exception {
        mvc.perform(post("/api/orders/create")
                        .param("type", "FREE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TWO_ITEMS_AT_100))
                .andExpect(status().is4xxClientError());
    }
}
