# syntax=docker/dockerfile:1
# Estágio 1: build com Maven (testes rodam no CI; aqui só empacota).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# O Maven Central às vezes recusa o download: tenta de novo antes de falhar o build.
RUN chmod +x mvnw && for i in 1 2 3 4 5; do \
        ./mvnw -q -B dependency:go-offline && exit 0; \
        echo "Download do Maven falhou (tentativa $i de 5)."; sleep $((i * 10)); \
    done; exit 1
COPY src/ src/
RUN ./mvnw -q -B package -DskipTests && cp target/rota-segura-api-*.jar app.jar

# Estágio 2: runtime enxuto, usuário sem privilégio.
FROM eclipse-temurin:21-jre
RUN groupadd --system rota && useradd --system --gid rota --no-create-home rota \
    && apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /app/app.jar app.jar
USER rota
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -Duser.timezone=America/Sao_Paulo"
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fs http://localhost:8080/actuator/health/liveness || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
