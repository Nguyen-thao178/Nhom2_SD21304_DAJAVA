# Stage 1: Build Spring Boot WAR
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -B -Dmaven.test.skip=true dependency:resolve dependency:resolve-plugins

COPY src ./src
RUN mvn -B -Dmaven.test.skip=true package

# Stage 2: Minimal JRE runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S polycafe && adduser -S polycafe -G polycafe

COPY --from=build /app/target/polycafe-api-0.1.0.war /app/app.war
RUN chown polycafe:polycafe /app/app.war

USER polycafe
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.war"]
