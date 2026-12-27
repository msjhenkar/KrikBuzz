# Stage 1: Build React frontend
FROM node:22-alpine AS frontend

WORKDIR /app

COPY frontend/package*.json ./

RUN npm ci

COPY frontend/ ./

RUN npm run build


# Stage 2: Build Spring Boot backend
FROM maven:3.9-eclipse-temurin-21 AS backend

WORKDIR /app

COPY settings.xml /app/settings.xml

COPY krikbuzz-backend/pom.xml ./

COPY krikbuzz-backend/src ./src

RUN mvn -s /app/settings.xml -B -ntp clean package -DskipTests


# Stage 3: Obtain Caddy reverse proxy
FROM caddy:2-alpine AS proxy


# Stage 4: Production runtime
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=proxy /usr/bin/caddy /usr/bin/caddy

COPY --from=backend /app/target/*.jar /app/app.jar

COPY --from=frontend /app/dist /srv

COPY Caddyfile /etc/caddy/Caddyfile

ENV PORT=10000

ENV SERVER_PORT=8080

ENV SERVER_ADDRESS=127.0.0.1

ENV SERVER_FORWARD_HEADERS_STRATEGY=framework

EXPOSE 10000

CMD ["bash", "-c", "java -XX:MaxRAMPercentage=60 -jar /app/app.jar & caddy run --config /etc/caddy/Caddyfile --adapter caddyfile & wait -n"]