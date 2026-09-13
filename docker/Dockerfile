# =========================
# FASE 1: BUILD
# =========================
FROM maven:3.9.9-eclipse-temurin-25-alpine AS build
# Consider updating to the latest patch version or a more secure tag if available
# Example (replace with the latest secure version after checking Docker Hub):
# FROM maven:3.9.9-eclipse-temurin-22-jammy-20240605 AS build

# Imposta la directory di lavoro
WORKDIR /app

# Copia pom.xml e scarica le dipendenze (per caching)
COPY pom.xml .
RUN mvn dependency:go-offline

# Copia il codice sorgente
COPY src ./src

# Build progetto e genera il jar
RUN mvn clean package -DskipTests

# =========================
# FASE 2: RUNTIME
# =========================
FROM eclipse-temurin:25-jre-alpine

WORKDIR /app

# Copia jar compilato dalla fase build
COPY --from=build /app/target/uni-journey-0.0.1-SNAPSHOT.jar app.jar

# Espone la porta dell'applicazione
EXPOSE 8081

# Variabili di ambiente per connessione al DB (modifica se vuoi)

# Avvia l'applicazione
ENTRYPOINT ["java", "-jar", "app.jar"]
# End of recent edits