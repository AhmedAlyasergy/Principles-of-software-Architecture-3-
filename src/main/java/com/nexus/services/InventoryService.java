package com.nexus.services;

import com.nexus.models.Product;
import com.nexus.persistence.FirestoreGateway;

public class InventoryService {

    // ADR-003: all Firestore calls go through the gateway (timeout + one retry).
    private final FirestoreGateway gateway = FirestoreGateway.getInstance();
    private InventoryManager eventManager;

    public InventoryService() {
    }

    public InventoryService(InventoryManager manager) {
        this.eventManager = manager;
    }

    // 1. Method to ADD a product (Logical and Clean)
    public void addProductToCloud(Product p) {
        try {
            // This line sends the object directly to Firebase (and now waits for the answer)
            gateway.call("add product " + p.getId(), db -> db.collection("inventory").document(p.getId()).set(p));
            System.out.println("Cloud Sync: Added " + p.getName());
        } catch (Exception e) {
            System.err.println("Error adding product: " + e.getMessage());
        }
    }

    // 2. Method to UPDATE quantity (Prevents unsafe operations)
    public void updateStockLevel(String productId, int newQuantity) {
        if (newQuantity < 0) {
            System.out.println("BLOCKED: Cannot have negative stock.");
            return;
        }
        // ADR-003: change stock inside a transaction (also re-checks "not negative")
        gateway.updateQuantityInTransaction(productId, current -> newQuantity);
    }

    // 3. Method to DELETE (Flexible feature)
    public void removeProductFromCloud(String productId) {
        gateway.call("remove product " + productId, db -> db.collection("inventory").document(productId).delete());
        System.out.println("Cloud Sync: Removed item " + productId);
    }

    public void updateStockInCloud(Product p) {
        try {
            gateway.call("update product " + p.getId(), db -> db.collection("inventory").document(p.getId()).set(p));
            // ADR-003: alerts only after the save succeeded
            if (eventManager != null) {
                eventManager.notifyObservers(p);
            }
        } catch (Exception e) {
            System.err.println("Cloud Sync Failed: " + e.getMessage());
        }
    }
}
