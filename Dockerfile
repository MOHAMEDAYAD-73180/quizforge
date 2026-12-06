# ---- Build stage: compile the Spring Boot jar with Maven ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# ---- Run stage: small Java runtime image ----
FROM eclipse-temurin:17-jre
WORKDIR /app
# run as a normal user, not root
RUN useradd --system --create-home quizforge
COPY --from=build /app/target/quizforge.jar app.jar
# the app may write a local H2 file in /app/data when no DATABASE_URL is set
RUN mkdir -p /app/data && chown -R quizforge /app
USER quizforge
# Render passes the port in $PORT (application.properties reads it)
EXPOSE 8080
ENTRYPOINT ["java", "-Xmx300m", "-jar", "app.jar"]
