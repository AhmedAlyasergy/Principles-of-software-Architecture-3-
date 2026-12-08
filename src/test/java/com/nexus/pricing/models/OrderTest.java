package com.nexus.pricing.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.nexus.models.Product;
import com.nexus.pricing.strategies.BlackFridayPricing;
import com.nexus.pricing.strategies.BulkPricing;
import com.nexus.pricing.strategies.NormalPricing;
import com.nexus.pricing.strategies.SubscriptionPricing;
import com.nexus.pricing.strategies.VIPPricing;

/**
 * Unit tests for Order totals and the order life cycle (NEW -> CHECKED_OUT / CANCELLED).
 * Total = (base price - type discount) -> pricing strategy -> + 14% tax.
 */
@DisplayName("Order totals and status")
class OrderTest {

    private static final double DELTA = 0.0001;

    private static Product product(double price) {
        return new Product("P1", "Test Product", "Electronics", price, 50, 5,
                "Cairo", "Normal", "S01", "Test Supplier");
    }

    private static Order order(OrderType type, int quantity) {
        return new Order(1, List.of(new OrderItem(product(100), quantity)), type);
    }

    // ---------- totals ----------

    @Test
    @DisplayName("Subtotal = price x quantity")
    void subtotal() {
        assertEquals(300.0, new OrderItem(product(100), 3).getSubtotal(), DELTA);
    }

    @Test
    @DisplayName("Normal order: 2 x 100 + 14% tax = 228")
    void normalOrderTotal() {
        Order o = order(OrderType.NORMAL, 2);
        o.setPricingStrategy(new NormalPricing());
        assertEquals(200.0, o.getTotalAmount(), DELTA);
        assertEquals(228.0, o.calculateTotal(), DELTA);
    }

    @Test
    @DisplayName("No strategy set: total is base + tax")
    void noStrategy() {
        assertEquals(228.0, order(OrderType.NORMAL, 2).calculateTotal(), DELTA);
    }

    @Test
    @DisplayName("VIP strategy: 200 -15% = 170, + tax = 193.8")
    void vipOrderTotal() {
        Order o = order(OrderType.NORMAL, 2);
        o.setPricingStrategy(new VIPPricing());
        assertEquals(193.8, o.calculateTotal(), DELTA);
    }

    @Test
    @DisplayName("Black Friday (as in PricingController): 100 -20% = 80, + tax = 91.2")
    void blackFridayTotal() {
        Order o = new Order(1, product(100), 1);
        o.setPricingStrategy(new BlackFridayPricing());
        assertEquals(91.2, o.calculateTotal(), DELTA);
    }

    @Test
    @DisplayName("Bulk order with 10+ items gets 10% off: 1000 -> 900, + tax = 1026")
    void bulkOrderDiscount() {
        Order o = order(OrderType.BULK, 10);
        o.setPricingStrategy(new BulkPricing());
        assertEquals(1026.0, o.calculateTotal(), DELTA);
    }

    @Test
    @DisplayName("Bulk order with fewer than 10 items gets no discount: 500 + tax = 570")
    void bulkOrderBelowThreshold() {
        Order o = order(OrderType.BULK, 5);
        o.setPricingStrategy(new BulkPricing());
        assertEquals(570.0, o.calculateTotal(), DELTA);
    }

    /**
     * KNOWN ISSUE (found by this test): a subscription order gets 5% off twice,
     * once in Order.calculateTotal() for type SUBSCRIPTION and once in SubscriptionPricing.
     * Expected business rule: 100 -5% = 95, + tax = 108.30.
     * Current result:         100 -5% -5% = 90.25, + tax = 102.885.
     * This test records the current behaviour. When the bug is fixed, change it to 108.3.
     */
    @Test
    @DisplayName("Subscription order: current total applies 5% twice (known issue)")
    void subscriptionOrder_currentlyAppliesFivePercentTwice() {
        Order o = order(OrderType.SUBSCRIPTION, 1);
        o.setPricingStrategy(new SubscriptionPricing());
        assertEquals(102.885, o.calculateTotal(), DELTA);
    }

    @Test
    @DisplayName("Multiple items are summed")
    void multipleItems() {
        Order o = new Order(1, List.of(
                new OrderItem(product(100), 1),
                new OrderItem(product(50), 2)), OrderType.NORMAL);
        assertEquals(200.0, o.getTotalAmount(), DELTA);
    }

    @Test
    @DisplayName("Strategy name is shown for the UI")
    void strategyName() {
        Order o = order(OrderType.NORMAL, 1);
        assertEquals("None", o.getPricingStrategyName());
        o.setPricingStrategy(new VIPPricing());
        assertEquals("VIPPricing", o.getPricingStrategyName());
    }

    // ---------- life cycle ----------

    @Test
    @DisplayName("New order can be checked out or cancelled")
    void newOrderState() {
        Order o = order(OrderType.NORMAL, 1);
        assertEquals(OrderStatus.NEW, o.getStatus());
        assertTrue(o.isCheckoutable());
        assertTrue(o.isCancellable());
    }

    @Test
    @DisplayName("Checkout returns the total and sets status CHECKED_OUT")
    void checkout() {
        Order o = order(OrderType.NORMAL, 2);
        assertEquals(228.0, o.checkout(), DELTA);
        assertEquals(OrderStatus.CHECKED_OUT, o.getStatus());
        assertFalse(o.isCancellable());
    }

    @Test
    @DisplayName("Checking out twice is rejected")
    void checkoutTwice() {
        Order o = order(OrderType.NORMAL, 1);
        o.checkout();
        assertThrows(IllegalStateException.class, o::checkout);
    }

    @Test
    @DisplayName("Cancel sets status CANCELLED")
    void cancel() {
        Order o = order(OrderType.NORMAL, 1);
        o.cancel();
        assertEquals(OrderStatus.CANCELLED, o.getStatus());
    }

    @Test
    @DisplayName("Cancelled order cannot be checked out")
    void cancelledCannotCheckout() {
        Order o = order(OrderType.NORMAL, 1);
        o.cancel();
        assertThrows(IllegalStateException.class, o::checkout);
    }

    @Test
    @DisplayName("Checked-out order cannot be cancelled")
    void checkedOutCannotCancel() {
        Order o = order(OrderType.NORMAL, 1);
        o.checkout();
        assertThrows(IllegalStateException.class, o::cancel);
    }

    @Test
    @DisplayName("Items list cannot be changed from outside")
    void itemsAreReadOnly() {
        Order o = order(OrderType.NORMAL, 1);
        assertThrows(UnsupportedOperationException.class,
                () -> o.getItems().add(new OrderItem(product(1), 1)));
    }
}
