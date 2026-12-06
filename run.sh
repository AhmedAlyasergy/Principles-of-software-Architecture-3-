#!/usr/bin/env sh
# Build and start Nexus (needs Java 17+, Maven, and serviceAccountKey.json in this folder)
cd "$(dirname "$0")" && mvn spring-boot:run
