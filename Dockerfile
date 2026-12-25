# syntax=docker/dockerfile:1
FROM maven:3.9.11-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2/repository mvn -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN mkdir -p /app/logs/elk && chown -R 10001:10001 /app
COPY --from=build /build/target/service-test-1.0-SNAPSHOT.jar /app/service-test.jar
COPY config/offer-versions.csv /app/config/offer-versions.csv
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/service-test.jar"]
