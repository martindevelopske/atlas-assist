# Build stage
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package

# Runtime stage: JRE only, non-root user
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 1001 atlasvoice
WORKDIR /app
COPY --from=build /build/target/voice-bridge.jar voice-bridge.jar
USER atlasvoice
EXPOSE 9092
ENTRYPOINT ["java", "-jar", "/app/voice-bridge.jar"]
