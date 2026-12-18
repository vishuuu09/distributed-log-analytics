# ---- Build stage ----
FROM maven:3.9.6-eclipse-temurin-21 AS build
WORKDIR /build

# Copy parent pom first for better layer caching on dependency resolution
COPY pom.xml /build/pom.xml
COPY log-ingestion-service/pom.xml /build/log-ingestion-service/pom.xml
COPY log-processing-service/pom.xml /build/log-processing-service/pom.xml
COPY analytics-service/pom.xml /build/analytics-service/pom.xml
COPY api-gateway/pom.xml /build/api-gateway/pom.xml

# Copy the wrapper (self-downloading script)
COPY mvnw /build/mvnw
RUN chmod +x /build/mvnw

# Download dependencies for all modules (cached unless poms change)
RUN ./mvnw -q -N dependency:go-offline || true

# Copy sources and build just this module
COPY api-gateway/src /build/api-gateway/src
RUN ./mvnw -q -pl api-gateway -am package -DskipTests

# ---- Runtime stage ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=build /build/api-gateway/target/*.jar app.jar

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q UP || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
