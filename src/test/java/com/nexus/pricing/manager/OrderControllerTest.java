package com.nexus.pricing.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.nexus.models.Product;
import com.nexus.pricing.models.Order;
import com.nexus.pricing.models.OrderItem;
import com.nexus.pricing.models.OrderStatus;
import com.nexus.pricing.models.OrderType;
import com.nexus.pricing.strategies.BulkPricing;
import com.nexus.pricing.strategies.NormalPricing;
import com.nexus.pricing.strategies.SubscriptionPricing;

/**
 * Unit tests for the order business layer:
 * Factory (OrderFactory), Command (CancelOrderCommand) and the OrderController that uses them.
 */
@DisplayName("Order management (Factory + Command)")
class OrderControllerTest {

    private OrderController controller;
    private List<OrderItem> items;

    @BeforeEach
    void setUp() {
        controller = new OrderController();
        Product p = new Product("P1", "Test Product", "Electronics", 100, 50, 5,
                "Cairo", "Normal", "S01", "Test Supplier");
        items = List.of(new OrderItem(p, 2));
    }

    // ---------- Factory ----------

    @Test
    @DisplayName("Factory picks the matching strategy for each order type")
    void factoryAssignsStrategy() {
        assertTrue(OrderFactory.createOrder(OrderType.NORMAL, 1, items).getPricingStrategy() instanceof NormalPricing);
        assertTrue(OrderFactory.createOrder(OrderType.BULK, 2, items).getPricingStrategy() instanceof BulkPricing);
        assertTrue(OrderFactory.createOrder(OrderType.SUBSCRIPTION, 3, items).getPricingStrategy() instanceof SubscriptionPricing);
    }

    @Test
    @DisplayName("Factory sets the order type")
    void factorySetsType() {
        assertEquals(OrderType.BULK, OrderFactory.createOrder(OrderType.BULK, 1, items).getType());
    }

    // ---------- create / view ----------

    @Test
    @DisplayName("Order IDs start at 1 and increase")
    void idsIncrease() {
        assertEquals(1, controller.createOrder(OrderType.NORMAL, items).getOrderId());
        assertEquals(2, controller.createOrder(OrderType.NORMAL, items).getOrderId());
    }

    @Test
    @DisplayName("Created order is active and can be viewed")
    void createAndView() {
        Order o = controller.createOrder(OrderType.NORMAL, items);
        assertEquals(o, controller.viewOrder(o.getOrderId()));
        assertEquals(1, controller.viewAllOrders().size());
    }

    @Test
    @DisplayName("Viewing an unknown order returns null")
    void viewUnknown() {
        assertNull(controller.viewOrder(999));
    }

    // ---------- checkout ----------

    @Test
    @DisplayName("Checkout returns total and moves the order to history")
    void checkoutMovesToHistory() {
        Order o = controller.createOrder(OrderType.NORMAL, items);

        assertEquals(228.0, controller.checkoutOrder(o.getOrderId()), 0.0001);
        assertEquals(0, controller.viewAllOrders().size());
        assertEquals(1, controller.viewOrderHistory().size());
        assertEquals(OrderStatus.CHECKED_OUT, controller.viewOrderHistory().get(0).getStatus());
    }

    @Test
    @DisplayName("Checkout of an unknown order is rejected")
    void checkoutUnknown() {
        assertThrows(IllegalArgumentException.class, () -> controller.checkoutOrder(999));
    }

    // ---------- cancel (Command) ----------

    @Test
    @DisplayName("CancelOrderCommand cancels the order")
    void cancelCommand() {
        Order o = OrderFactory.createOrder(OrderType.NORMAL, 1, items);
        new CancelOrderCommand(o).execute();
        assertEquals(OrderStatus.CANCELLED, o.getStatus());
    }

    @Test
    @DisplayName("Cancel moves the order to history as CANCELLED")
    void cancelMovesToHistory() {
        Order o = controller.createOrder(OrderType.NORMAL, items);
        controller.cancelOrder(o.getOrderId());

        assertEquals(0, controller.viewAllOrders().size());
        assertEquals(OrderStatus.CANCELLED, controller.viewOrderHistory().get(0).getStatus());
    }

    @Test
    @DisplayName("Cancelling an already processed order is rejected")
    void cancelTwice() {
        Order o = controller.createOrder(OrderType.NORMAL, items);
        controller.checkoutOrder(o.getOrderId());
        assertThrows(IllegalArgumentException.class, () -> controller.cancelOrder(o.getOrderId()));
    }

    @Test
    @DisplayName("History cannot be changed from outside")
    void historyIsReadOnly() {
        assertThrows(UnsupportedOperationException.class,
                () -> controller.viewOrderHistory().add(null));
    }
}
