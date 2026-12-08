# ADR-009: Persistence package and automated architecture rules (ArchUnit)

| Field | Content |
|---|---|
| **ADR number & title** | ADR-009 – Enforce the layered architecture with ArchUnit |
| **Status** | Accepted, Implemented (8 Dec 2026) |
| **Date & deciders** | 8 December 2026 – Ahmed Alyasergy (proposed), with Nour Maatouk, Reem Hussien and Jana Samir |
| **Context** | ADR-001 chose closed layers (Presentation → Business → Persistence). In the code, Firestore was called directly from controllers and services, `FirebaseService` sat in the `services` package, and nothing stopped new code from breaking the layers again. M3 asks how we prevent architecture erosion. |
| **Alternatives considered** | **1 – Code review only.** Pros: no tooling. Cons: easy to miss; nothing fails when a rule is broken. **2 – Split into Maven modules per layer.** Pros: the compiler enforces boundaries. Cons: big restructuring of a working prototype, conflicts with the per-component ownership of ADR-007. **3 – ArchUnit rules run as unit tests.** Pros: small; rules are readable and run on every build; a violation fails `test.cmd`. Cons: rules are only as good as we write them; checks bytecode, not runtime behaviour. |
| **Decision** | Option 3. A new `com.nexus.persistence` package holds `FirestoreGateway` and `FirebaseService` (moved from `services`). `ArchitectureRulesTest` checks 8 rules: persistence does not depend on upper layers; nobody calls controllers; domain models and pricing patterns are framework-free; no package cycles; only persistence reaches Firebase; only persistence waits on a Firestore future; the logged-in user is read only in `com.nexus.security`; nothing depends on the legacy `com.nexus.orders` package. |
| **Rationale** | Turns the ADR-001/003/004 decisions into automatic checks with very little change to working code. |
| **Consequences** | **Positive:** the old problems (direct Firestore calls that hung for 30 s, a global session) cannot come back silently; moving `FirebaseService` removed the only package cycle. **Negative:** controllers still live in mixed packages (e.g. `services.InventoryController`), so layers are identified by annotation, not by package name; rules must be updated when the structure changes. |
