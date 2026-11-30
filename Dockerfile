# Image d'exécution : on embarque l'artéfact déjà construit, testé et publié sur Nexus
# par le pipeline (même binaire de bout en bout => traçabilité).
FROM eclipse-temurin:17-jre-alpine

ARG JAR_FILE=target/library-app.jar
ARG VERSION=dev
ARG REVISION=local

LABEL org.opencontainers.image.title="library-app" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.revision="${REVISION}" \
      org.opencontainers.image.description="API bibliothèque - projet DevOps 5A"

# Mises à jour de sécurité de l'image de base + utilisateur non root
RUN apk upgrade --no-cache \
 && addgroup -S -g 10001 app && adduser -S -u 10001 -G app app

WORKDIR /app
COPY ${JAR_FILE} app.jar
RUN chown app:app /app/app.jar

USER 10001:10001
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
