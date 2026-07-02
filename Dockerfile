# Use Maven image for the build stage
FROM maven:3.8.6-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src ./src
RUN mvn package -DskipTests

# Use a lightweight JDK image for the final stage
FROM eclipse-temurin:17-jdk-jammy
WORKDIR /app
COPY --from=build /app/target/comment-backend-1.0.0.jar .
ENTRYPOINT ["java", "-jar", "comment-backend-1.0.0.jar"]