# ==============================================================================
# Stage 1: Build React SPA (Vite) + copy public/media into Spring static folder
# ==============================================================================
FROM node:24-alpine AS frontend-build
WORKDIR /app/frontend

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

COPY frontend/ ./
RUN npm run build

# ==============================================================================
# Stage 2: Build Spring Boot executable JAR (Java 21)
# ==============================================================================
FROM maven:3.9-eclipse-temurin-21-alpine AS backend-build
WORKDIR /app/backend

COPY backend/pom.xml ./
RUN mvn -B dependency:go-offline

COPY backend/src ./src
COPY --from=frontend-build /app/backend/src/main/resources/static ./src/main/resources/static

RUN mvn -B package -DskipTests \
    && cp target/toeic-backend-0.0.1-SNAPSHOT.jar /app/app.jar

# ==============================================================================
# Stage 3: Minimal Java 21 Runtime Image for Render Web Service (512MB Free)
# ==============================================================================
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup \
    && mkdir -p /tmp/gotoeic-uploads \
    && chown -R appuser:appgroup /app /tmp/gotoeic-uploads

COPY --from=backend-build --chown=appuser:appgroup /app/app.jar /app/app.jar

USER appuser

ENV PORT=8080
ENV SPRING_PROFILES_ACTIVE=prod
ENV APP_UPLOAD_DIR=/tmp/gotoeic-uploads

EXPOSE 8080

# Container-aware JVM limits tuned for Render Free 512MB RAM
ENTRYPOINT ["sh", "-c", "exec java -XX:MaxRAMPercentage=70.0 -XX:InitialRAMPercentage=25.0 -XX:MaxMetaspaceSize=128m -Djava.security.egd=file:/dev/./urandom -jar /app/app.jar"]
