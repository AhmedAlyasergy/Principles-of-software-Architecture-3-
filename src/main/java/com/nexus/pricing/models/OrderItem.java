package com.nexus.pricing.models;

import com.nexus.models.Product;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public class OrderItem {
    private final Product product;
    private final int quantity;

    // @JsonCreator lets Spring build an OrderItem from the request JSON
    // (the class has no empty constructor because its fields are final).
    @JsonCreator
    public OrderItem(@JsonProperty("product") Product product,
                     @JsonProperty("quantity") int quantity) {
        this.product = product;
        this.quantity = quantity;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public double getSubtotal() {
        return product.getPrice() * quantity;
    }

    @Override
    public String toString() {
        return "OrderItem{" +
                "product=" + product.getName() +
                ", quantity=" + quantity +
                ", subtotal=" + getSubtotal() +
                '}';
    }
}