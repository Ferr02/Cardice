# Imatge del backend de Cardice per a Cloud Run.
# Fase 1: compila el jar amb Maven. Fase 2: només el JRE, el jar i el catàleg de BGG.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
# Els tests es passen abans de desplegar (en local), no ací: el de context necessita MySQL.
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 cardice
COPY --from=build /src/target/*.jar app.jar
# Volcat de BoardGameGeek: s'importa sol la primera vegada que la taula catalog_game està buida.
COPY boardgames_ranks.csv ./
USER cardice
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
