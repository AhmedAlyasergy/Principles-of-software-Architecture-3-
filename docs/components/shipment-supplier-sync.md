# Component: Shipment & Supplier Sync

**Owner:** Jana Mohamed Samir

## Responsibility
Lists delivery methods, dispatches shipments (domestic or international), and syncs supplier data with the legacy supplier system. It also exposes the supplier list/create API.

## Patterns
Abstract Factory (shipping/factory), Bridge (shipping/bridge: product × delivery method), Adapter (shipping/adapter: legacy supplier system)

## External data / systems
Firestore (via persistence.FirestoreGateway (+ persistence.FirebaseService)), Legacy Supplier System (stubbed, through SupplierShippingAdapter)

## Depends on
Core platform (models.Supplier, models.Manager, persistence.FirestoreGateway (+ persistence.FirebaseService), security.CurrentUser)

## Files in this component
- `src/main/java/com/nexus/services/SupplierController.java`
- `src/main/java/com/nexus/shipping/DeliveryMethodResponse.java`
- `src/main/java/com/nexus/shipping/DispatchRequest.java`
- `src/main/java/com/nexus/shipping/LegacySupplierRequest.java`
- `src/main/java/com/nexus/shipping/ShipmentRecord.java`
- `src/main/java/com/nexus/shipping/ShippingController.java`
- `src/main/java/com/nexus/shipping/ShippingService.java`
- `src/main/java/com/nexus/shipping/adapter/LegacySupplierSystem.java`
- `src/main/java/com/nexus/shipping/adapter/SupplierShippingAdapter.java`
- `src/main/java/com/nexus/shipping/adapter/SupplierShippingPort.java`
- `src/main/java/com/nexus/shipping/bridge/BulkShipmentProduct.java`
- `src/main/java/com/nexus/shipping/bridge/DeliveryMethod.java`
- `src/main/java/com/nexus/shipping/bridge/DropShipDelivery.java`
- `src/main/java/com/nexus/shipping/bridge/ExpressDelivery.java`
- `src/main/java/com/nexus/shipping/bridge/InternationalExpressDelivery.java`
- `src/main/java/com/nexus/shipping/bridge/InternationalStandardDelivery.java`
- `src/main/java/com/nexus/shipping/bridge/PhysicalProduct.java`
- `src/main/java/com/nexus/shipping/bridge/ShippableProduct.java`
- `src/main/java/com/nexus/shipping/bridge/StandardDelivery.java`
- `src/main/java/com/nexus/shipping/bridge/SubscriptionShipmentProduct.java`
- `src/main/java/com/nexus/shipping/factory/DomesticShippingFactory.java`
- `src/main/java/com/nexus/shipping/factory/InternationalShippingFactory.java`
- `src/main/java/com/nexus/shipping/factory/ShippingFactory.java`
- `src/main/resources/suppliers.csv`
