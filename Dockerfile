# =====================================================================
# Etapa 1 — Build: compila y empaqueta el jar ejecutable con Maven
# =====================================================================
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Primero solo el POM para cachear la descarga de dependencias (capa estable)
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Ahora el código y el empaquetado (los tests se corren en CI, no en la imagen)
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# =====================================================================
# Etapa 2 — Extracción de capas del jar (mejor cacheo en runtime)
# =====================================================================
FROM build AS layers
WORKDIR /build
RUN java -Djarmode=layertools -jar target/*.jar extract --destination extracted

# =====================================================================
# Etapa 3 — Runtime: imagen mínima con JRE, usuario no-root
# =====================================================================
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Usuario sin privilegios (buena práctica de seguridad)
RUN addgroup -S app && adduser -S app -G app && chown app:app /app
USER app

# Copia por capas: dependencias (cambian poco) antes que la aplicación (cambia siempre)
COPY --from=layers --chown=app:app /build/extracted/dependencies/ ./
COPY --from=layers --chown=app:app /build/extracted/spring-boot-loader/ ./
COPY --from=layers --chown=app:app /build/extracted/snapshot-dependencies/ ./
COPY --from=layers --chown=app:app /build/extracted/application/ ./

EXPOSE 8080

# Healthcheck contra el endpoint público de Actuator (wget viene en busybox/alpine)
HEALTHCHECK --interval=15s --timeout=3s --start-period=40s --retries=5 \
    CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

# Launcher de Spring Boot 3.2+ para jar por capas
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
