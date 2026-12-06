# Build stage: compile and package the jar (tests run in CI / locally, not in the image build)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q clean package -DskipTests

# Run stage: small JRE image, non-root user
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 paysplit
COPY --from=build /app/target/*.jar app.jar
USER paysplit
EXPOSE 8080
# Fits the 512 MB free tier on Render
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
ENTRYPOINT ["java", "-jar", "app.jar"]
