# ---------- Etapa de construccion ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
# Descarga dependencias en una capa cacheable
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean package -DskipTests

# ---------- Etapa de ejecucion ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/gestion-guias-despacho-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
