package com.nexus.pricing.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexus.models.Product;
import com.nexus.pricing.manager.PricingManager;
import com.nexus.pricing.models.Order;
import com.nexus.pricing.strategies.BlackFridayPricing;
import com.nexus.persistence.DataStoreUnavailableException;
import com.nexus.persistence.FirestoreGateway;

@RestController
@RequestMapping("/api/pricing")
public class PricingController {

    @GetMapping("/calculate/{id}")
    public double calculate(@PathVariable String id) {

        try {

            // ADR-003: timeout + one retry through the gateway
            var doc = FirestoreGateway.getInstance()
                    .call("price product " + id, db -> db.collection("inventory").document(id).get());

            Product product = doc.toObject(Product.class);

            Order order = new Order(1, product, 1);
            order.setPricingStrategy(new BlackFridayPricing());

            return order.calculateTotal();

        } catch (DataStoreUnavailableException e) {
            throw e; // answered as 503 by ApiErrorHandler instead of a silent -1
        } catch (Exception e) {
            return -1;
        }
    }
}