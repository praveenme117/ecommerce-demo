FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY backend/pom.xml ./
COPY backend/src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar
ENV JAVA_TOOL_OPTIONS="-Xmx256m"
USER 10001
CMD if [ -n "$RENDER_DATABASE_URL" ]; then export DB_URL="jdbc:postgresql://${RENDER_DATABASE_URL##*@}"; fi; exec java -jar app.jar
