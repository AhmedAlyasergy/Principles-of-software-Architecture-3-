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
Dockerfile           container image (build + run stages)
docker-compose.yml   single-command start: docker compose up --build
run.sh / run.cmd     local start without Docker
test.sh / test.cmd   run all tests in a Maven container
src/test/java/...    unit + integration tests
src/main/java/com/nexus/...
src/main/resources/  CSV seed data + static web UI
docs/components/     one page per component
```

## Setup and run

Every option needs a Firebase service account key. Put it at `./serviceAccountKey.json` (next to `pom.xml`). It is git-ignored and excluded from the Docker image, so **never commit it**.

### Option A: Docker (recommended, single command)

Requirements: Docker Desktop (or Docker Engine + Compose v2). No Java or Maven needed.

```bash
docker compose up --build
```

Then open http://localhost:8080/login.html

- Port 8080 already used (e.g. by Jenkins)? Pick a free port, e.g. `set NEXUS_PORT=8085` (Windows cmd) or `export NEXUS_PORT=8085` (macOS), before `docker compose up`, then open http://localhost:8085/login.html
- Stop: `Ctrl+C`, then `docker compose down`
- View the restock audit log: `docker compose exec nexus-api cat restock_requests_audit.csv`

How it works: the `Dockerfile` builds the jar with Maven in a build stage and runs it on a Java 17 JRE image. `docker-compose.yml` mounts the Firebase key as a Docker secret at `/run/secrets/firebase_key` (passed to the app through `FIREBASE_SERVICE_ACCOUNT`) and keeps the audit log in the `nexus-data` volume.

### Option B: local Java

Requirements: Java 17+ and Maven 3.9+.

1. Start the app: `./run.sh` (macOS/Linux) or `run.cmd` (Windows). Both run `mvn spring-boot:run`. In VS Code you can also run `MainApp.java` directly.
2. Open http://localhost:8080/login.html

### Demo accounts

Login uses the manager ID only (no password). On startup the app seeds managers, inventory and suppliers into Firestore from the CSV files in `src/main/resources`.

| Manager ID | Name | Section |
|---|---|---|
| `M00` | Global Manager | All |
| `M01` | Nour Maatouk | Cairo |
| `M02` | Dania Elbakri | Alexandria |
| `M03` | Ahmed Atef | Giza |

## Availability tactic: Firestore timeout + retry (ADR-003)

Every Firestore call goes through `com.nexus.persistence.FirestoreGateway`:

1. Wait at most **1 s** for Firestore to answer.
2. No answer or connection error: wait **0.5 s**, then try **once more**.
3. Still failing: log `DATA_STORE_UNAVAILABLE` and answer **HTTP 503** (`com.nexus.web.ApiErrorHandler`):
   `{"code":"DATA_STORE_UNAVAILABLE","message":"Database unreachable, please try again.", ...}`

Stock changes run inside a Firestore transaction that re-reads the quantity and refuses a negative result.
Restock alerts (Observer) are sent only after the save succeeded. Worst case is about 2.5 s (limit: 3 s).

Tune without code changes: `FIRESTORE_TIMEOUT_MS` and `FIRESTORE_RETRY_DELAY_MS` (environment variables, also passed through `docker-compose.yml`).

## Automated tests

Tests need no Firebase key and no network access to Firestore.

| Test class | Type | What it checks |
|---|---|---|
| `PricingStrategyTest` | Unit | Strategy pattern: Normal, VIP (-15%), Black Friday (-20%), Subscription (-5%), Bulk |
| `PriceDecoratorTest` | Unit | Decorator pattern: gift wrap (+50), insurance (+100), stacking |
| `GlobalConfigManagerTest` | Unit | Singleton: one instance (also under 20 threads), 14% tax |
| `OrderTest` | Unit | Order totals per type + tax, status rules (NEW -> CHECKED_OUT / CANCELLED) |
| `OrderControllerTest` | Unit | Factory picks the strategy, Command cancels, active orders vs history |
| `OrderApiIntegrationTest` | Integration | REST API with JSON: create -> checkout / cancel, 404 error responses |
| `FirestoreGatewayTest` | Unit | Tactic 1 (ADR-003): 1 s timeout, one retry after 0.5 s, failure reported in < 3 s, business errors not retried |
| `ApiErrorHandlerTest` | Unit (web) | A database outage is answered as HTTP 503 `DATA_STORE_UNAVAILABLE` |

Run them:

- With Docker (no Java/Maven needed): `test.cmd` (Windows) or `./test.sh` (macOS/Linux)
- With local Maven: `mvn test`
- In VS Code: open the Testing panel and click Run All

Results are in `target/surefire-reports`.

## Team

| Member | Module |
|---|---|
| Nour Ahmed Maatouk | Inventory (and core platform) |
| Ahmed Fawzy Alyasergy | Pricing & Promotions |
| Reem Hussien | Order Management |
| Jana Mohamed Samir | Shipment & Supplier Sync |
