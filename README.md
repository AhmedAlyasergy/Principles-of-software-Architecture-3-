# Nexus Logistics System

CSE4203 Principles of Software Architecture, Team ANRJ (AAST).

Nexus is a logistics and fulfilment system with four modules: Inventory, Pricing & Promotions, Order Management, and Shipment & Supplier Sync. It is a Spring Boot REST backend that serves an HTML/CSS/JS web UI and stores its data in Firebase Cloud Firestore.

## Architecture summary

The architecture is a layered style with closed layers (Presentation → Business → Persistence → Firestore), and MVC sits inside the Presentation layer. ADR-001 in the Milestone 2 SAD records this decision. The code is grouped by **component (module)**, and each module has one owner:

| Component (C4 L3) | Owner | Java packages / files | UI | REST base path |
|---|---|---|---|---|
| Core platform (entry point, Firebase access, auth & session, domain models) | Nour Maatouk | `com.nexus.MainApp`, `com.nexus.models`, `services.FirebaseService`, `services.DatabaseSeeder`, `services.AuthController`, `services.SessionManager` | `login.html`, `index.html`, `style.css` | `/api/auth` |
| Inventory & Restock | Nour Maatouk | `services.Inventory*`, `Warehouse*`, `StockObserver`, `EmailAlertSystem`, `Manager{Subject,Observer}`, `GlobalManagerM00`, `RestockSystem`, `NotificationController` | `index.html` | `/api/inventory`, `/api/notifications`, `/api/request-restock`, `/api/contact-supplier` |
| Pricing & Promotions | Ahmed Alyasergy | `pricing.controller.PricingController`, `pricing.manager.PricingManager`, `pricing.strategies`, `pricing.decorators`, `pricing.singleton` | `pricing.html` | `/api/pricing` |
| Order Management | Reem Hussien | `pricing.controller.OrderManagementController`, `pricing.manager.{OrderController, OrderFactory, CancelOrderCommand}`, `pricing.models`, `orders` (legacy) | `order.html`, `checkout.html` | `/api/orders` |
| Shipment & Supplier Sync | Jana Samir | `com.nexus.shipping` (adapter, bridge, factory), `services.SupplierController` | — | `/api/shipping`, `/api/suppliers` |

Each module's own document is in `docs/components/`.

### Design patterns in the code
Singleton (`GlobalConfigManager`, `SessionManager`, `FirebaseService`) · Observer (stock alerts, restock notifications) · Strategy (pricing) · Decorator (gift wrap, insurance) · Factory / Abstract Factory (orders, shipping) · Command (order cancel) · Adapter (legacy supplier) · Bridge (product × delivery method).

## Repository structure

```
pom.xml              Maven build (Spring Boot 3.1.5, Java 17)
run.sh / run.cmd     one-command start
src/main/java/com/nexus/...
src/main/resources/  CSV seed data + static web UI
docs/components/     one page per component
```

## Setup and run

Requirements: Java 17+, Maven 3.9+, and a Firebase service account key.

1. Put your Firebase key at `./serviceAccountKey.json`. It is git-ignored, so **never commit it**.
2. Start the app: `./run.sh` (macOS/Linux) or `run.cmd` (Windows). Both run `mvn spring-boot:run`.
3. Open http://localhost:8080/login.html

On startup, the app seeds managers, inventory and suppliers from the CSV files in `src/main/resources`. Demo accounts are the manager rows in `managers.csv`.

## Team

| Member | Module |
|---|---|
| Nour Ahmed Maatouk | Inventory (and core platform) |
| Ahmed Fawzy Alyasergy | Pricing & Promotions |
| Reem Hussien | Order Management |
| Jana Mohamed Samir | Shipment & Supplier Sync |
