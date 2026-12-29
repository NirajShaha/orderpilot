# syntax=docker/dockerfile:1
FROM maven:3.10.3-eclipse-temurin-25-alpine AS build
WORKDIR /workspace
COPY . .
ARG SERVICE
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -pl "${SERVICE}" -am -DskipTests package && cp "/workspace/${SERVICE}/target/${SERVICE}-0.1.0-SNAPSHOT.jar" /workspace/app.jar

FROM eclipse-temurin:25-jre-alpine AS runtime
WORKDIR /app
RUN apk upgrade --no-cache \
    && addgroup -S app && adduser -S app -G app
COPY --from=build /workspace/app.jar /app/app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]