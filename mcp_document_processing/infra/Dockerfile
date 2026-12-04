FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN mvn -B -pl mcp-worker -am -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/mcp-worker/target/mcp-worker-1.0-SNAPSHOT.jar /app/worker.jar
EXPOSE 50051
ENTRYPOINT ["java", "-jar", "/app/worker.jar"]