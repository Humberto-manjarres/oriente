# syntax=docker/dockerfile:1

# Imagen del microservicio oriente. Se construye en dos etapas:
#   1. build:   compila con el wrapper de Gradle y JDK 17, y separa el jar en capas.
#   2. runtime: solo JRE 17 y las capas del jar, ejecutándose con un usuario sin privilegios.
#
# Construir:  docker build -t oriente:0.0.1-SNAPSHOT .
# La conexión a Mongo, RabbitMQ y Keycloak se pasa con variables de entorno al ejecutar
# (ver CLAUDE.md, sección Docker). La imagen no contiene credenciales.

# ---------- Etapa 1: compilación ----------
FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /workspace

# Primero el wrapper y la configuración de Gradle; el código va después para aprovechar la caché de capas.
COPY gradlew settings.gradle build.gradle lombok.config ./
COPY gradle gradle
COPY src src

# La caché de Gradle se monta entre construcciones (no queda en la imagen).
# Las pruebas no se ejecutan aquí: OrienteApplicationTests necesita Mongo; se corren con ./gradlew test.
RUN --mount=type=cache,target=/root/.gradle \
    chmod +x gradlew \
 && ./gradlew --no-daemon --console=plain bootJar \
 && cp build/libs/*.jar application.jar \
 && java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# ---------- Etapa 2: ejecución ----------
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN groupadd --system spring && useradd --system --gid spring --no-create-home spring

# Capas ordenadas de la que menos cambia a la que más cambia.
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER spring
EXPOSE 8080

# La JVM ajusta el heap al límite de memoria del contenedor.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"

ENTRYPOINT ["java", "-jar", "application.jar"]
