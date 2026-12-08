package com.nexus.pricing.models;

import java.util.Collections;
import java.util.List;
import java.util.ArrayList;
import com.nexus.models.Product;
import com.nexus.pricing.strategies.PricingStrategy;
import com.nexus.pricing.singleton.GlobalConfigManager;
import com.fasterxml.jackson.annotation.JsonIgnore;

public class Order {
    private int orderId;
    private List<OrderItem> items;
    private OrderStatus status;
    private OrderType type;
    private PricingStrategy pricingStrategy;

    // Backward compatibility constructor
    public Order(int orderId, Product product, int quantity) {
        this.orderId = orderId;
        this.items = new ArrayList<>();
        this.items.add(new OrderItem(product, quantity));
        this.status = OrderStatus.NEW;
        this.type = OrderType.NORMAL; // default
        this.pricingStrategy = null; // Will be set later
    }

    public Order(int orderId, List<OrderItem> items) {
        this.orderId = orderId;
        this.items = new ArrayList<>(items);
        this.status = OrderStatus.NEW;
        this.type = OrderType.NORMAL; // default
        this.pricingStrategy = null;
    }

    public Order(int orderId, List<OrderItem> items, OrderType type) {
        this.orderId = orderId;
        this.items = new ArrayList<>(items);
        this.status = OrderStatus.NEW;
        this.type = type;
        this.pricingStrategy = null;
    }

    public int getOrderId() {
        return orderId;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public OrderStatus getStatus() {
        return status;
    }

    public OrderType getType() {
        return type;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public boolean isCancellable() {
        return status == OrderStatus.NEW;
    }

    public boolean isCheckoutable() {
        return status == OrderStatus.NEW;
    }

    public double getTotalBasePrice() {
        return getTotalAmount();
    }

    public double getTotalAmount() {
        return items.stream()
                .mapToDouble(OrderItem::getSubtotal)
                .sum();
    }

    public double calculateTotal() {
        double base = getTotalAmount();
        // Apply type-specific discounts
        if (type == OrderType.BULK) {
            int totalQuantity = items.stream().mapToInt(OrderItem::getQuantity).sum();
            if (totalQuantity >= 10) {
                base *= (1 - 0.10); // 10% discount
            }
        }
        // Subscription 5% discount is applied only by SubscriptionPricing (strategy),
        // not here as well; applying it in both places gave 5% off twice.
        // Then apply pricing strategy
        double discountedPrice;
        if (pricingStrategy != null) {
            discountedPrice = pricingStrategy.applyDiscount(base);
        } else {
            discountedPrice = base;
        }
        double tax = discountedPrice * GlobalConfigManager.getInstance().getTaxRate();
        return discountedPrice + tax;
    }

    public void setPricingStrategy(PricingStrategy pricingStrategy) {
        this.pricingStrategy = pricingStrategy;
    }

    // Hidden from JSON: strategy classes have no fields, so Jackson cannot
    // serialize them (this caused HTTP 500 on /api/orders/create and /all).
    @JsonIgnore
    public PricingStrategy getPricingStrategy() {
        return pricingStrategy;
    }

    // Readable strategy name shown in JSON instead of the raw object.
    public String getPricingStrategyName() {
        return pricingStrategy == null ? "None" : pricingStrategy.getClass().getSimpleName();
    }

    // Final price (type discount + strategy + tax) shown before checkout.
    public double getEstimatedTotal() {
        return calculateTotal();
    }

    public double checkout() {
        if (!isCheckoutable()) {
            throw new IllegalStateException("Order " + orderId + " cannot be checked out in status " + status);
        }
        setStatus(OrderStatus.CHECKED_OUT);
        return calculateTotal();
    }

    public void cancel() {
        if (!isCancellable()) {
            throw new IllegalStateException("Order " + orderId + " cannot be cancelled in status " + status);
        }
        setStatus(OrderStatus.CANCELLED);
    }

    @Override
    public String toString() {
        return "Order{" +
                "orderId=" + orderId +
                ", type=" + type +
                ", status=" + status +
                ", items=" + items +
                ", totalAmount=" + calculateTotal() +
                '}';
    }
}