# ADR-007: Repository organised by component, flat Maven layout

| Field | Content |
|---|---|
| **ADR number & title** | ADR-007 – Repository structure by component |
| **Status** | Accepted, Implemented (6–7 Dec 2026) |
| **Date & deciders** | 7 December 2026 – Ahmed Alyasergy (proposed), with Nour Maatouk, Reem Hussien and Jana Samir |
| **Context** | The previous-term repository nested the source under `latestupdatenexues/nexus-pricing-promotions-module/`, included a bundled Maven copy, a broken `mvnw`, IDE files and runtime CSV logs, and did not show which member owned which component. M3 asks for a clean repository and commits from all members. |
| **Alternatives considered** | **1 – Keep the old repository.** Pros: no work. Cons: confusing layout, build files pointing to nested paths, ownership not visible. **2 – Split into one repository per component.** Pros: very clear ownership. Cons: the system is one deployable Spring Boot unit (ADR-001); four repos would need a multi-module build. **3 – One repository, standard Maven layout, code unchanged, each member pushes their own component.** Pros: clean, builds with standard tools, ownership visible in history and in a component → package table. Cons: packages are not yet renamed per component (e.g. order classes live under `pricing`). |
| **Decision** | Option 3: new repository `Principles-of-software-Architecture-3-`, flat `src/main/...`, code byte-identical at the move; pushed in the order Nour → Ahmed → Reem → Jana; `docs/components/*.md` per component; mapping table in the README. |
| **Rationale** | Gives a clean, standard build and shows every member's contribution, without risky code changes. |
| **Consequences** | **Positive:** standard `mvn` / Docker build; all four members appear in the commit history. **Negative:** package names still reflect the old code (Order Management under `com.nexus.pricing`); the unused legacy package `com.nexus.orders` remains (kept isolated by an ArchUnit rule, see ADR-009; removal planned for M4). |
