# syntax=docker/dockerfile:1.7
# The application is a WAR for a servlet container, so the runtime image is
# Tomcat 9 (Java EE 8 / javax.servlet), matching src/main/webapp/WEB-INF/web.xml.
# === Stage 1: Build with cached dependencies ===
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# Cache dependency resolution separately from source changes
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
COPY checkstyle.xml spotbugs-exclude.xml pmd-ruleset.xml ./
RUN mvn -B -q clean package -DskipTests

# === Stage 2: Runtime (Tomcat 9 on JRE 17) ===
FROM tomcat:9-jdk17-temurin
WORKDIR /usr/local/tomcat

# Drop the default webapps so only this application is served
RUN rm -rf webapps/*

COPY --from=build /app/target/quanlythuvien.war webapps/ROOT.war

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC -Dfile.encoding=UTF-8"
ENV CATALINA_OPTS="-Duser.timezone=Asia/Ho_Chi_Minh"

EXPOSE 8080
CMD ["catalina.sh", "run"]
