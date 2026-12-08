# ADR-006: Run the system with Docker Compose; Firebase key as a Docker secret

| Field | Content |
|---|---|
| **ADR number & title** | ADR-006 – Containerised deployment with Docker Compose |
| **Status** | Accepted, Implemented (8 Dec 2026) |
| **Date & deciders** | 8 December 2026 – Ahmed Alyasergy (proposed), with Nour Maatouk, Reem Hussien and Jana Samir |
| **Context** | M3 requires the prototype to run with one documented command. In M2 the backend was started with `run.cmd` and needed Java 17 and Maven on the machine; the deployment view noted Docker as the M3 plan. The Firebase service-account key must never be in the image or on GitHub (M2 risk R-02). |
| **Alternatives considered** | **1 – Keep `run.cmd` / `mvn spring-boot:run`.** Pros: nothing new. Cons: needs Java + Maven installed; Windows-only script; not one command on every OS. **2 – Single `docker run` with a hand-built image.** Pros: no Compose. Cons: long command with ports, volumes and secrets that people type wrong. **3 – Dockerfile + `docker-compose.yml`.** Pros: one command (`docker compose up --build`) on any OS; key mounted as a secret at run time; settings (port, Firestore timeouts) in one file. Cons: needs Docker Desktop; first build downloads ~300 MB. |
| **Decision** | Option 3. Multi-stage `Dockerfile` (Maven build stage → Java 17 JRE run stage). `docker-compose.yml` mounts `serviceAccountKey.json` as the Docker secret `/run/secrets/firebase_key` (read through `FIREBASE_SERVICE_ACCOUNT`), keeps audit CSV files in the `nexus-data` volume, and exposes `${NEXUS_PORT:-8080}`. `.dockerignore` keeps the key, `target/` and `.git` out of the build. |
| **Rationale** | Meets the "single command" requirement and keeps the secret out of the image and the repository. |
| **Consequences** | **Positive:** verified on a team laptop – image builds in ~5 min the first time, app starts in ~1 s; the same command works for every member and the examiner. **Negative:** Docker is now a requirement; port 8080 was already used on one laptop (Jenkins), solved with `NEXUS_PORT`; the startup banner still prints port 8080 (container port). |
