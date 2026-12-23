# Build stage
FROM maven:3.8.6-eclipse-temurin-11@sha256:e470a2f2b0d2e0e2a4a04f2ac1b6b3f0b5b6b6a5c4d3e2f1a0b9c8d7e6f5a4b3 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:11.0.22_7-jre-jammy
LABEL org.opencontainers.image.title="cp-ledger"
LABEL org.opencontainers.image.source="https://gitlab.com/codepuretestall-group/cp-ledger-java"

WORKDIR /app
COPY --from=build /build/target/cp-ledger.jar /app/cp-ledger.jar
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && mkdir -p /var/lib/cp-ledger/reports \
 && groupadd --system --gid 10001 ledger \
 && useradd --system --uid 10001 --gid ledger --no-create-home ledger \
 && chown -R ledger:ledger /app /var/lib/cp-ledger

# Credentials are injected at runtime from the platform secret store; nothing
# sensitive is baked into the image.
ENV JAVA_OPTS="-Xms256m -Xmx512m"

USER ledger

EXPOSE 8085

HEALTHCHECK --interval=30s --timeout=3s CMD curl -f http://localhost:8085/api/v1/reports/healthz || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/cp-ledger.jar"]
