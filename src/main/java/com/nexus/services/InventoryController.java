package com.nexus.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexus.models.Manager;
import com.nexus.models.Product;
import com.nexus.persistence.FirestoreGateway;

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

            Manager current = SessionManager.getInstance().getCurrentManager();
            String section = (current == null) ? "" : current.getSection();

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