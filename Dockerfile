# Build stage — Java 17 toolchain, pinned by digest.
FROM maven:3.9-eclipse-temurin-17@sha256:1a352420f7aba21f5ad08df31bab55f74c013fb491f1ae8ab1dd7ff9ed698584 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# Runtime stage — minimal Alpine JRE 17, pinned by digest (content trust). Alpine
# carries far fewer OS-package CVEs than the Ubuntu (jammy) base this used before.
FROM eclipse-temurin:17-jre-alpine@sha256:2b4113ae80e31f103b284dd3bc3e008add670cf8555417b5b289fa1128f2f0a3
LABEL org.opencontainers.image.title="cp-ledger"
LABEL org.opencontainers.image.source="https://gitlab.com/codepuretestall-group/cp-ledger-java"

WORKDIR /app
COPY --from=build /build/target/cp-ledger.jar /app/cp-ledger.jar
RUN apk add --no-cache curl \
 && mkdir -p /var/lib/cp-ledger/reports \
 && addgroup -S -g 10001 ledger \
 && adduser -S -D -H -u 10001 -G ledger ledger \
 && chown -R ledger:ledger /app /var/lib/cp-ledger

# Credentials are injected at runtime from the platform secret store; nothing
# sensitive is baked into the image.
ENV JAVA_OPTS="-Xms256m -Xmx512m"

USER ledger

EXPOSE 8085

HEALTHCHECK --interval=30s --timeout=3s CMD curl -f http://localhost:8085/api/v1/reports/healthz || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/cp-ledger.jar"]
