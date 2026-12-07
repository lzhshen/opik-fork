# Build stage: only a container runtime is needed on the developer machine.
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /opt/management-service
COPY --from=builder /build/target/management-service.jar ./management-service.jar
RUN useradd --system --no-create-home app
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/opt/management-service/management-service.jar"]
