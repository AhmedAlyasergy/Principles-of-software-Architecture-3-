# Nexus Logistics System

CSE4203 Principles of Software Architecture, Team ANRJ (AAST).

Nexus is a logistics and fulfilment system with four modules: Inventory, Pricing & Promotions, Order Management, and Shipment & Supplier Sync. It is a Spring Boot REST backend that serves an HTML/CSS/JS web UI and stores its data in Firebase Cloud Firestore.

## Architecture summary

The architecture is a layered style with closed layers (Presentation → Business → Persistence → Firestore), and MVC sits inside the Presentation layer. ADR-001 in the Milestone 2 SAD records this decision. The code is grouped by **component (module)**, and each module has one owner:

| Component (C4 L3) | Owner | Java packages / files | UI | REST base path |
|---|---|---|---|---|
| Core platform (entry point, domain models, seeding, login) | Nour Maatouk | `com.nexus.MainApp`, `com.nexus.models`, `services.DatabaseSeeder`, `services.AuthController` | `login.html`, `index.html`, `style.css`, `nexus-api.js` | `/api/auth` |
| Inventory & Restock | Nour Maatouk | `services.Inventory*`, `Warehouse*`, `StockObserver`, `EmailAlertSystem`, `Manager{Subject,Observer}`, `GlobalManagerM00`, `RestockSystem`, `NotificationController` | `index.html` | `/api/inventory`, `/api/notifications`, `/api/request-restock`, `/api/contact-supplier` |
| Pricing & Promotions | Ahmed Alyasergy | `pricing.controller.PricingController`, `pricing.manager.PricingManager`, `pricing.strategies`, `pricing.decorators`, `pricing.singleton` | `pricing.html` | `/api/pricing` |
| Order Management | Reem Hussien | `pricing.controller.OrderManagementController`, `pricing.manager.{OrderController, OrderFactory, CancelOrderCommand}`, `pricing.models`, `orders` (legacy, unused) | `order.html`, `checkout.html` | `/api/orders` |
| Shipment & Supplier Sync | Jana Samir | `com.nexus.shipping` (adapter, bridge, factory), `services.SupplierController` | — | `/api/shipping`, `/api/suppliers` |
| Security (ADR-004, added in M3) | Team | `com.nexus.security` (`SecurityConfig`, `FirestoreUserDetailsService`, `NexusUser`, `CurrentUser`, `SecurityAuditLog`) | `nexus-api.js` | all `/api/**` |
| Persistence (ADR-003, added in M3) | Team | `com.nexus.persistence` (`FirestoreGateway`, `FirebaseService`, `DataStoreUnavailableException`) | — | — |
| API error handling (ADR-003/005) | Team | `com.nexus.web.ApiErrorHandler` | — | all `/api/**` |

Each module's own document is in `docs/components/`.

### Layers (ADR-001) → code

| Layer | Code |
|---|---|
| Presentation (View) | `src/main/resources/static/*.html`, `style.css`, `nexus-api.js` |
| Presentation (Controller) | every `@RestController` class, `com.nexus.web` |
| Business | non-controller classes in `com.nexus.services`; `pricing.{manager,strategies,decorators,singleton}`; `shipping.{adapter,bridge,factory}`; `com.nexus.security` |
| Persistence | `com.nexus.persistence` (the only code that talks to Firestore) |
| Domain models | `com.nexus.models`, `pricing.models` |
| Database (external) | Firebase Cloud Firestore |

### Preventing architecture erosion

`src/test/java/com/nexus/architecture/ArchitectureRulesTest.java` (ArchUnit) checks these rules on every `mvn test` / `test.cmd`; a violation fails the build:

| Rule | From |
|---|---|
| Persistence does not depend on controllers, web, security or business packages | ADR-001 |
| No class calls a controller (controllers are the top layer) | ADR-001 |
| Domain models and pricing patterns use no Spring, Firebase or persistence code | ADR-001 |
| No dependency cycles between the top-level packages | ADR-001 |
| Only `com.nexus.persistence` reaches Firebase / `FirebaseService` | ADR-003 |
| Only `com.nexus.persistence` waits on a Firestore future (so every call has the timeout) | ADR-003 |
| The logged-in user is read only in `com.nexus.security` (and `AuthController` for login) | ADR-004 |
| Nothing depends on the unused legacy `com.nexus.orders` package | Technical debt |

### Design patterns in the code
Singleton (`GlobalConfigManager`, `FirebaseService`, `FirestoreGateway`) · Observer (stock alerts, restock notifications) · Strategy (pricing) · Decorator (gift wrap, insurance) · Factory / Abstract Factory (orders, shipping) · Command (order cancel) · Adapter (legacy supplier) · Bridge (product × delivery method). The old global `SessionManager` singleton was removed in M3 (ADR-004).

## Repository structure

```
pom.xml              Maven build (Spring Boot 3.1.5, Java 17)
Dockerfile           container image (build + run stages)
docker-compose.yml   single-command start: docker compose up --build
run.sh / run.cmd     local start without Docker
test.sh / test.cmd   run all tests in a Maven container
src/test/java/...    unit, integration and architecture (ArchUnit) tests
src/main/java/com/nexus/...
src/main/resources/  CSV seed data + static web UI
docs/components/     one page per component
docs/adr/            architecture decision records added in Milestone 3
docs/*.postman_collection.json   security demo (Postman / Apidog)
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

Log in with **manager ID + password**. On startup the app seeds managers (with BCrypt password hashes), inventory and suppliers into Firestore from the CSV files in `src/main/resources`.

| Manager ID | Password | Name | Branch | Role |
|---|---|---|---|---|
| `M00` | `Global@2026` | Global Manager | All | GLOBAL_MANAGER (sees all branches, contacts suppliers, receives restock requests) |
| `M01` | `Cairo@2026` | Nour Maatouk | Cairo | BRANCH_MANAGER |
| `M02` | `Alex@2026` | Dania Elbakri | Alexandria | BRANCH_MANAGER |
| `M03` | `Giza@2026` | Ahmed Atef | Giza | BRANCH_MANAGER |

These are demo passwords for the course prototype; only their hashes are stored. Change them in `managers.csv` (column `password_hash`) for any real use.

## Availability tactic: Firestore timeout + retry (ADR-003)

Every Firestore call goes through `com.nexus.persistence.FirestoreGateway`:

1. Wait at most **1 s** for Firestore to answer.
2. No answer or connection error: wait **0.5 s**, then try **once more**.
3. Still failing: log `DATA_STORE_UNAVAILABLE` and answer **HTTP 503** (`com.nexus.web.ApiErrorHandler`):
   `{"code":"DATA_STORE_UNAVAILABLE","message":"Database unreachable, please try again.", ...}`

Stock changes run inside a Firestore transaction that re-reads the quantity and refuses a negative result.
A transaction needs about three round trips, so it gets **one attempt with a 2.5 s limit** (no retry) instead of 1 s + retry; this was measured in Milestone 3 (two 1 s attempts both timed out).
Restock alerts (Observer) are sent only after the save succeeded. Worst case is about 2.5 s (limit: 3 s).

Tune without code changes: `FIRESTORE_TIMEOUT_MS`, `FIRESTORE_RETRY_DELAY_MS` and `FIRESTORE_TX_TIMEOUT_MS` (environment variables, also passed through `docker-compose.yml`).

## Security tactic: sessions + authorization (ADR-004)

Implemented with Spring Security (`com.nexus.security`):

- **Authenticate:** ID + password, checked against a BCrypt hash in Firestore (`FirestoreUserDetailsService`).
- **Own session per browser:** server-side session (`JSESSIONID` cookie: HttpOnly, SameSite=Lax, 30 min idle timeout). This replaces the old global `SessionManager`, where the last login became the manager for everyone. Logout: `POST /api/auth/logout`.
- **Authorize:**

  | Endpoint | Who |
  |---|---|
  | `/api/auth/login`, `/api/auth/session`, `/api/auth/csrf` | everyone |
  | `/api/contact-supplier` | M00 only |
  | `/api/request-restock` | branch managers, **own branch only** |
  | every other `/api/**` | any logged-in manager |

- **CSRF protection** on every POST (`XSRF-TOKEN` cookie → `X-XSRF-TOKEN` header; `static/nexus-api.js` adds it for the web pages).
- **Errors:** `401 {"code":"UNAUTHENTICATED"}`, `403 {"code":"FORBIDDEN"}` or `403 {"code":"CSRF_TOKEN_INVALID"}`.
- **Audit trail:** logins, failed logins, logouts, 401s and 403s go to the log and to `security_audit.csv`
  (Docker: `docker compose exec nexus-api cat security_audit.csv`).
- Over HTTPS set `SESSION_COOKIE_SECURE=true` so the session cookie is sent only over TLS.

**Demo with Postman / Apidog:** import `docs/Nexus_Security_Demo.postman_collection.json`, set `baseUrl` (default `http://localhost:8085`) and run the 17 requests in order. Each one has the expected status in its name and automatic tests.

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
| `SecurityIntegrationTest` | Integration (security) | ADR-004: 401 without login, password check, two independent sessions, logout, M00-only and own-branch rules (403), CSRF, audit, 503 on DB outage during login |
| `NexusUserTest` | Unit | Roles and the own-branch rule |
| `SecurityCsrfCookieTest` | Integration (security) | CSRF token is issued as the XSRF-TOKEN cookie |
| `ArchitectureRulesTest` | Architecture (ArchUnit) | 8 dependency rules from ADR-001/003/004 (see above) |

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
