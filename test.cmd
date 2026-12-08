@echo off
REM Run all automated tests inside a Maven container (no local Java/Maven needed).
REM Reports are written to target\surefire-reports
docker run --rm -v "%cd%":/build -v nexus-m2:/root/.m2 -w /build maven:3.9-eclipse-temurin-17 mvn -B test
