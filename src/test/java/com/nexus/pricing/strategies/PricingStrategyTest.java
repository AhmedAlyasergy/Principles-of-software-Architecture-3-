package com.nexus.pricing.strategies;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the Strategy pattern in the Pricing component.
 * Each strategy is tested on its own, with no Firebase or Spring.
 */
@DisplayName("Pricing strategies (Strategy pattern)")
class PricingStrategyTest {

    private static final double DELTA = 0.0001;
    private static final double BASE = 100.0;

    @Test
    @DisplayName("NormalPricing returns the price unchanged")
    void normalPricing_noDiscount() {
        assertEquals(100.0, new NormalPricing().applyDiscount(BASE), DELTA);
    }

    @Test
    @DisplayName("VIPPricing gives 15% off")
    void vipPricing_fifteenPercentOff() {
        assertEquals(85.0, new VIPPricing().applyDiscount(BASE), DELTA);
    }

    @Test
    @DisplayName("BlackFridayPricing gives 20% off")
    void blackFridayPricing_twentyPercentOff() {
        assertEquals(80.0, new BlackFridayPricing().applyDiscount(BASE), DELTA);
    }

    @Test
    @DisplayName("SubscriptionPricing gives 5% off")
    void subscriptionPricing_fivePercentOff() {
        assertEquals(95.0, new SubscriptionPricing().applyDiscount(BASE), DELTA);
    }

    @Test
    @DisplayName("BulkPricing strategy is a placeholder (bulk discount is applied in Order)")
    void bulkPricing_isPlaceholder() {
        assertEquals(100.0, new BulkPricing().applyDiscount(BASE), DELTA);
    }

    @Test
    @DisplayName("Strategies are interchangeable through the PricingStrategy interface")
    void strategiesAreInterchangeable() {
        PricingStrategy[] strategies = {
            new NormalPricing(), new VIPPricing(), new BlackFridayPricing(), new SubscriptionPricing()
        };
        double[] expected = {100.0, 85.0, 80.0, 95.0};

        for (int i = 0; i < strategies.length; i++) {
            assertEquals(expected[i], strategies[i].applyDiscount(BASE), DELTA,
                    strategies[i].getClass().getSimpleName());
        }
    }

    @Test
    @DisplayName("Zero price stays zero for every strategy")
    void zeroPrice_staysZero() {
        assertEquals(0.0, new VIPPricing().applyDiscount(0), DELTA);
        assertEquals(0.0, new BlackFridayPricing().applyDiscount(0), DELTA);
        assertEquals(0.0, new SubscriptionPricing().applyDiscount(0), DELTA);
    }
}
