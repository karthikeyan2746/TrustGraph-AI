FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* && useradd -r -u 1001 trustgraph
WORKDIR /app
COPY --from=build /app/target/trustgraph-backend-1.0.0.jar app.jar
USER trustgraph
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --retries=10 CMD curl -fs http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
