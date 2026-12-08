package com.nexus.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexus.models.Product;
import com.nexus.persistence.FirestoreGateway;
import com.nexus.security.CurrentUser;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    @GetMapping("/list")
    public List<Product> getLiveInventory() {
        List<Product> list = new ArrayList<>();
        // ADR-003: timeout + one retry; if Firestore is down this throws and the API answers 503.
        var documents = FirestoreGateway.getInstance()
                .call("list inventory", db -> db.collection("inventory").get())
                .getDocuments();
        try {

            // ADR-004: branch of the manager logged in on THIS browser (own session)
            String section = CurrentUser.section();

            for (var doc : documents) {
                Product p = doc.toObject(Product.class);
                if (section == null || section.isBlank()) continue;
                if (section.equalsIgnoreCase("All") || section.equalsIgnoreCase(p.getWarehouse())) {
                    list.add(p);
                }
            }
        } catch (Exception e) {
            System.err.println("Error fetching from Firebase: " + e.getMessage());
        }
        return list;
    }
}