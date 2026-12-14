# Stage 1: build jar
# Lay ban Maven kem Java 17
FROM maven:3.9.9-eclipse-temurin-17-alpine AS build

# Copy source code and pom file vao app folder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src

# Chay package de build backend
RUN mvn package -DskipTests -B

# Stage 2: image chạy JRE và jar.
# Su dung eclipse-temurin de
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-jar", "app.jar"]