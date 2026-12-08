# Component: Inventory & Core Platform

**Owner:** Nour Ahmed Maatouk

## Responsibility
Owns stock levels per branch, low-stock alerts, and the restock workflow (branch request → M00 approval → supplier contact). It also provides the platform the other modules build on: the Spring Boot entry point, Firestore access, login/session, and the shared domain models (Product, Manager, Supplier).

## Patterns
Singleton (FirebaseService, FirestoreGateway), Observer (InventoryManager → StockObserver / EmailAlertSystem / WarehouseLogger; ManagerSubject → ManagerObserver / GlobalManagerM00)

## External data / systems
Firestore (through FirestoreGateway), the local CSV restock audit log (written by RestockSystem)

## Depends on
None. Every other module depends on this one.

## Files in this component
- `src/main/java/com/nexus/MainApp.java`
- `src/main/java/com/nexus/models/Manager.java`
- `src/main/java/com/nexus/models/Product.java`
- `src/main/java/com/nexus/models/Supplier.java`
- `src/main/java/com/nexus/services/AuthController.java`
- `src/main/java/com/nexus/services/DatabaseSeeder.java`
- `src/main/java/com/nexus/services/EmailAlertSystem.java`
- `src/main/java/com/nexus/persistence/FirebaseService.java`
- `src/main/java/com/nexus/services/GlobalManagerM00.java`
- `src/main/java/com/nexus/services/InventoryController.java`
- `src/main/java/com/nexus/services/InventoryManager.java`
- `src/main/java/com/nexus/services/InventoryService.java`
- `src/main/java/com/nexus/services/ManagerObserver.java`
- `src/main/java/com/nexus/services/ManagerSubject.java`
- `src/main/java/com/nexus/services/NotificationController.java`
- `src/main/java/com/nexus/services/RestockSystem.java`
- `src/main/java/com/nexus/security/CurrentUser.java` (replaces the removed SessionManager, ADR-004)
- `src/main/java/com/nexus/services/StockObserver.java`
- `src/main/java/com/nexus/services/Warehouse.java`
- `src/main/java/com/nexus/services/WarehouseLogger.java`
- `src/main/resources/inventory.csv`
- `src/main/resources/managers.csv`
- `src/main/resources/static/NexuesLogo.png`
- `src/main/resources/static/index.html`
- `src/main/resources/static/login.html`
- `src/main/resources/static/style.css`
