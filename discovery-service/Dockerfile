# syntax=docker/dockerfile:1
# Étape 1 : compilation Maven sur JDK 21 (glibc) ; seule la couche POM du réacteur est mise en cache en premier.
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Copie tous les POM du réacteur en premier pour optimiser le cache Docker des dépendances.
COPY pom.xml ./
COPY discovery-service/pom.xml discovery-service/
COPY config-service/pom.xml config-service/
COPY customer-Service/pom.xml customer-Service/
COPY account-client/pom.xml account-client/
COPY api-gateway-service/pom.xml api-gateway-service/
COPY ebank-ai-agent/pom.xml ebank-ai-agent/

COPY discovery-service/src discovery-service/src

ARG MAVEN_ARGS="-Daether.connector.http.retryHandler.count=6 -Daether.connector.http.retryHandler.interval=10000"
RUN --mount=type=cache,target=/root/.m2 \
    --mount=type=secret,id=maven_settings \
    sh -eu -c ' \
      SETTINGS_ARG=""; \
      if [ -f /run/secrets/maven_settings ]; then SETTINGS_ARG="-s /run/secrets/maven_settings"; fi; \
      mvn -B -ntp ${SETTINGS_ARG} ${MAVEN_ARGS} -pl discovery-service -am package -DskipTests \
    ' \
    && JAR=$(find discovery-service/target -maxdepth 1 -type f -name '*.jar' ! -name 'original-*' ! -name '*.original' ! -name '*-sources.jar' ! -name '*-javadoc.jar' | head -n 1) \
    && test -n "$JAR" && cp "$JAR" /workspace/app.jar

# Étape 2 : runtime JRE 21 glibc non-root ; bash permet la sonde /dev/tcp sans installer curl.
FROM eclipse-temurin:21-jre-noble
RUN groupadd --system app && useradd --system --gid app --home-dir /app --no-create-home app
WORKDIR /app
COPY --from=build --chown=app:app /workspace/app.jar /app/app.jar
USER app
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"
EXPOSE 8761
# exec remplace le shell par la JVM afin que SIGTERM déclenche l'arrêt gracieux Spring Boot.
ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS} -jar /app/app.jar"]
