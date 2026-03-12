# Stage 1: Build the application
FROM eclipse-temurin:17-jdk-alpine AS builder
WORKDIR /app

# Copy the wrapper and dependency files
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .

# Download dependencies offline (so Docker caches this layer)
RUN ./mvnw dependency:go-offline

# Copy application source code
COPY src src

# Build the jar skipping tests
RUN ./mvnw clean package -DskipTests

# Stage 2: Create a minimal runtime image
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Non-root user for security
RUN addgroup -S ticketgroup && adduser -S ticketuser -G ticketgroup
USER ticketuser:ticketgroup

# Copy the built jar from the builder stage
COPY --from=builder /app/target/*.jar app.jar

# Expose port (adjust if your app uses a different one)
EXPOSE 8080

# Command to run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
