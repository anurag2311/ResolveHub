FROM node:22-alpine AS frontend
WORKDIR /build/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /build
COPY pom.xml ./
RUN mvn -B dependency:go-offline
COPY src ./src
COPY --from=frontend /build/src/main/resources/static ./src/main/resources/static
RUN mvn -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S resolvehub && adduser -S resolvehub -G resolvehub && mkdir /app/data && chown resolvehub:resolvehub /app/data
COPY --from=backend /build/target/resolvehub-0.0.1-SNAPSHOT.jar /app/resolvehub.jar
USER resolvehub
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/resolvehub.jar"]
