# Multi-stage Docker build for FlagForge Server
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /workspace

# Copy Maven files
COPY pom.xml .
COPY flagforge-server/pom.xml flagforge-server/
COPY flagforge-spring-boot-starter/pom.xml flagforge-spring-boot-starter/
COPY flagforge-sample-app/pom.xml flagforge-sample-app/

# Copy sources
COPY flagforge-server/src flagforge-server/src
COPY flagforge-spring-boot-starter/src flagforge-spring-boot-starter/
COPY flagforge-sample-app/src flagforge-sample-app/

# Build layered jar using Maven wrapper or offline maven
RUN apk add --no-cache maven
RUN mvn clean package -DskipTests

# Runtime Stage
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S flagforge && adduser -S flagforge -G flagforge
USER flagforge:flagforge

WORKDIR /app
COPY --from=builder /workspace/flagforge-server/target/flagforge-server-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
