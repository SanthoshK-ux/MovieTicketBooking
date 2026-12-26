# ============================================================
#  SmartMovieBooking — Dockerfile for Render.com deployment
#  Stage 1: build fat JAR
#  Stage 2: minimal runtime image
# ============================================================

# --- BUILD stage ---
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app

# Copy Maven wrapper + pom first (layer cache)
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -q

# Copy source and build
COPY src/ src/
RUN ./mvnw clean package -DskipTests -q

# --- RUN stage ---
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Create uploads directory
RUN mkdir -p /app/uploads/movies /app/uploads/food

# Copy JAR from build stage
COPY --from=build /app/target/smart-movie-booking-1.0.0.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
