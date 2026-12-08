package com.nexus.shipping;

import com.nexus.persistence.FirestoreGateway;
import com.nexus.shipping.bridge.ShippableProduct;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ShippingService {

    private static final Logger LOGGER = Logger.getLogger(ShippingService.class.getName());
    // ADR-003: all Firestore calls go through the gateway (timeout + one retry).
    // If Firestore is down the gateway throws DataStoreUnavailableException and the API answers 503,
    // instead of reporting success for a shipment that was never saved.
    private final FirestoreGateway gateway = FirestoreGateway.getInstance();

    public ShipmentRecord dispatch(ShippableProduct product, String destination) {
        ShipmentRecord record = product.ship(destination);
        persistShipment(record);
        return record;
    }

    public List<ShipmentRecord> listShipments() {
        List<ShipmentRecord> records = new ArrayList<>();
        var docs = gateway.call("list shipments", db -> db.collection("shipments").get()).getDocuments();
        for (var doc : docs) {
            records.add(doc.toObject(ShipmentRecord.class));
        }
        return records;
    }

    public boolean updateShipmentStatus(String shipmentId, String newStatus) {
        try {
            gateway.call("update shipment " + shipmentId,
                    db -> db.collection("shipments").document(shipmentId).update("status", newStatus));
            return true;
        } catch (IllegalArgumentException | IllegalStateException e) {
            LOGGER.log(Level.SEVERE, "Error updating shipment status for " + shipmentId, e);
            return false;
        }
    }

    private void persistShipment(ShipmentRecord record) {
        gateway.call("save shipment " + record.getShipmentId(),
                db -> db.collection("shipments").document(record.getShipmentId()).set(record));
        System.out.println("Cloud Sync: Shipment " + record.getShipmentId() + " persisted.");
    }
}
