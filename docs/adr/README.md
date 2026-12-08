# Architecture Decision Records – Milestone 3 changes

ADR-001 … ADR-005 are in the Milestone 2 SAD. These records cover the design changes made while building the Milestone 3 prototype (course template, Appendix A).

| ADR | Title | Status | Relation to M2 |
|---|---|---|---|
| [ADR-004 (rev. 2)](ADR-004-rev2-authentication-and-sessions.md) | Authentication and session management – implemented | Accepted, Implemented | Supersedes ADR-004 rev. 1 ("Proposed") |
| [ADR-006](ADR-006-docker-compose-deployment.md) | Run the system with Docker Compose; Firebase key as a Docker secret | Accepted, Implemented | Updates the Deployment view |
| [ADR-007](ADR-007-repository-by-component.md) | Repository organised by component, flat Maven layout | Accepted, Implemented | Updates the Component view note |
| [ADR-008](ADR-008-transaction-timeout.md) | Separate timeout policy for Firestore transactions | Accepted, Implemented | Amends ADR-003 |
| [ADR-009](ADR-009-persistence-package-and-archunit.md) | Persistence package + automated architecture rules (ArchUnit) | Accepted, Implemented | Enforces ADR-001/003/004 |
