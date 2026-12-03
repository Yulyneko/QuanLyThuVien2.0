# syntax=docker/dockerfile:1.7
# === Stage 1: Build with cached dependencies ===
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# Cache dependency resolution separately from source changes
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
COPY checkstyle.xml spotbugs-exclude.xml pmd-ruleset.xml ./
RUN mvn -B -q clean package -DskipTests

# === Stage 2: Runtime (minimal JRE) ===
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Non-root user (security hardening)
RUN addgroup -S app && adduser -S app -G app

COPY --from=build /app/target/quanlythuvien-*.jar app.jar
RUN mkdir -p /app/logs && chown -R app:app /app

USER app
EXPOSE 8080

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC"
ENV LOG_DIR=/app/logs

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
