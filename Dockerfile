# Nexus Backend API – container image
# Two stages: build the Spring Boot jar with Maven, then run it on a small JRE image.

# ---------- Stage 1: build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Download dependencies first (cached unless pom.xml changes)
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Compile and package the application
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- Stage 2: run ----------
FROM eclipse-temurin:17-jre
WORKDIR /app

COPY --from=build /build/target/*.jar /app/nexus.jar

# The Firebase key is NOT in the image. docker-compose mounts it as a secret
# and FirebaseService reads its path from this variable.
ENV FIREBASE_SERVICE_ACCOUNT=/run/secrets/firebase_key

# Working directory for runtime files (restock_requests_audit.csv)
WORKDIR /app/data

EXPOSE 8080
ENTRYPOINT ["java", "-Djava.net.preferIPv4Stack=true", "-jar", "/app/nexus.jar"]
