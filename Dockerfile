# syntax=docker/dockerfile:1

# =========================
# Stage 1: build
# =========================
FROM eclipse-temurin:25-jdk-alpine AS build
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
    && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# =========================
# Stage 2: runtime
# =========================
FROM eclipse-temurin:25-jre-alpine

# OS security fixes released after the base image was published (e.g. zlib, musl).
RUN apk upgrade --no-cache \
    && addgroup -S unijourney && adduser -S -G unijourney unijourney
WORKDIR /app

# Layers from least to most frequently changing, for better image layer reuse.
COPY --from=build --chown=unijourney:unijourney /workspace/extracted/dependencies/ ./
COPY --from=build --chown=unijourney:unijourney /workspace/extracted/spring-boot-loader/ ./
COPY --from=build --chown=unijourney:unijourney /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=unijourney:unijourney /workspace/extracted/application/ ./
# logback-spring.xml writes to ./logs.
RUN mkdir logs && chown unijourney:unijourney logs

USER unijourney
EXPOSE 8081 8082

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"

# Readiness group, not the aggregate /actuator/health: that one also includes external
# dependencies such as the SMTP server (mail), which shouldn't make the container unhealthy.
HEALTHCHECK --interval=15s --timeout=5s --start-period=120s --retries=5 \
    CMD wget -q -O /dev/null http://127.0.0.1:8082/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
