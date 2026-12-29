# syntax=docker/dockerfile:1

# =========================
# Stage 1: build
# =========================
# Base images pinned by digest: the same commit always builds on the same bytes. Dependabot (docker
# ecosystem) opens a PR when a new image is published under the tag, so the pin does not go stale.
FROM eclipse-temurin:25-jdk-alpine@sha256:22edbb1021420ae6e248519d1af07577742314d67d4c60fcbb2e285b7e47fa78 AS build
WORKDIR /workspace

# Maven wrapper + pom first, so the dependency layer is cached until pom.xml changes.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# The wrapper may be checked out with CRLF line endings on Windows.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
    && cp target/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination extracted

# =========================
# Stage 2: runtime
# =========================
FROM eclipse-temurin:25-jre-alpine@sha256:69c2a26e9894016e274c880fa542956d005b3755f84db765145185e87405bd89

# No `apk upgrade`: it made two builds of the same commit differ. OS fixes arrive with the base
# image's new digest (Dependabot), and the Trivy gate in CI stops an image with known CRITICALs.
# Fixed numbers: Kubernetes checks "not root" on the number (deploy/chart/values.yaml repeats it).
RUN addgroup -S -g 101 unijourney && adduser -S -u 100 -G unijourney unijourney
WORKDIR /app

# Layers from least to most frequently changing, for better image layer reuse. Without --launcher
# the application is a plain app.jar with its libraries in lib/: the AOT cache below needs jars on
# the class path, not the exploded BOOT-INF/classes directory.
COPY --from=build --chown=unijourney:unijourney /workspace/extracted/dependencies/ ./
COPY --from=build --chown=unijourney:unijourney /workspace/extracted/spring-boot-loader/ ./
COPY --from=build --chown=unijourney:unijourney /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=unijourney:unijourney /workspace/extracted/application/ ./
# logback-spring.xml writes to ./logs.
RUN mkdir logs && chown unijourney:unijourney logs

# Same JVM options for the training run below and at run time. 65% of the container for the heap: metaspace,
# code and the rest take about 470 MB under load, so with 75% the two together could exceed the 1536 MB limit.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65.0 -XX:+ExitOnOutOfMemoryError"

# AOT cache (JDK 25, JEP 483/514/515): a training run starts the Spring context and stops right after
# the refresh (spring.context.exit=onRefresh, before any listener or scheduler starts). The JVM
# records the classes it loaded and linked and the methods' profiles into app.aot; at every start it
# maps that file and skips the work: the context is up in about half the time. Nothing is reachable
# during the build, so the training run has no Vault (every config import optional), placeholder
# secrets, no Flyway, no Hibernate metadata lookup and no Kafka topic creation: none of them is
# contacted before the context is refreshed. The cache must come from this very JVM, hence this stage;
# it runs as root (the file only needs to be readable) and leaves the logs directory empty.
# BuildKit on CI passes its own OTEL_* tracing variables (unix socket endpoint) into RUN: drop them,
# OpenTelemetry would read them and refuse the endpoint.
RUN for v in $(env | sed -n 's/^\(OTEL_[A-Z0-9_]*\)=.*/\1/p'); do unset "$v"; done; \
    DB_URL=jdbc:postgresql://localhost:1/training \
    EMAIL_USERNAME=training@unijourney.test MAIL_USERNAME=training MAIL_PASSWORD=training \
    GOOGLE_CLIENT_ID=training GOOGLE_CLIENT_SECRET=training \
    GITHUB_CLIENT_ID=training GITHUB_CLIENT_SECRET=training \
    RABBITMQ_STOMP_USERNAME=training RABBITMQ_STOMP_PASSWORD=training \
    java -XX:AOTCacheOutput=app.aot \
        -Dspring.context.exit=onRefresh \
        -Dspring.config.on-not-found=ignore \
        -Dspring.cloud.vault.enabled=false \
        -Dspring.flyway.enabled=false \
        -Dspring.jpa.hibernate.ddl-auto=none \
        -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
        -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
        -Dspring.kafka.admin.auto-create=false \
        -jar app.jar \
    && test -s app.aot \
    && rm -rf logs/*

USER unijourney
EXPOSE 8081 8082

# Readiness group, not the aggregate /actuator/health: that one also includes external
# dependencies such as the SMTP server (mail), which shouldn't make the container unhealthy.
HEALTHCHECK --interval=15s --timeout=5s --start-period=120s --retries=5 \
    CMD wget -q -O /dev/null http://127.0.0.1:8082/actuator/health/readiness || exit 1

# -XX:AOTCache: if the file does not match this JVM it is ignored with a warning, never an error.
ENTRYPOINT ["java", "-XX:AOTCache=app.aot", "-jar", "app.jar"]
