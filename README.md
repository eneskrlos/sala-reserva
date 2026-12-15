# API REST — Reserva de Salas de Reuniones

API REST en **Java 17 + Spring Boot 3.3** para gestionar salas y reservas de reuniones, con
PostgreSQL + Flyway, autenticación JWT y documentación OpenAPI/Swagger.

## Funcionalidad

- Crear y listar **salas**.
- Crear, listar y cancelar **reservas** (cada reserva tiene sala, responsable, inicio y fin).
- Si la sala ya está ocupada en ese horario, la creación devuelve **409**. Datos inválidos → **400**
  con detalle por campo.
- Listado de reservas con filtro por **sala** y por **fecha**, con **paginación**.
- Los endpoints que **crean o cancelan** requieren **JWT**; los de **consulta** son públicos.
- **Autorización por roles**: crear salas requiere rol **`ADMIN`** (un `USER` autenticado recibe
  **403**).
- **Refresh tokens**: el login devuelve un *access token* corto y un *refresh token* largo;
  `POST /api/auth/refresh` emite un nuevo *access token* sin volver a introducir credenciales.
- **Reglas de negocio** al crear una reserva (todas devuelven **400**): no se permite reservar en
  el **pasado**, la **duración máxima** es de 4 h, la franja debe estar dentro del **horario
  permitido** (09:00–18:00, sin cruzar la medianoche) y la **sala debe estar activa**. Los límites
  son configurables (ver *Variables de entorno*).
- **Filtro por fecha con zona horaria explícita**: el día del filtro `fecha` se interpreta en la
  zona indicada en el parámetro `zona` (IANA zone id); si se omite, se usa una zona por defecto
  configurable (no UTC codificado).
- **Filtros y orden adicionales** en el listado de reservas: por `responsable` (contiene), `estado`
  (`ACTIVA`/`CANCELADA`) y rango de días (`desde`/`hasta`), con orden configurable por varios campos.
- **Gestión de usuarios**: cada usuario puede **cambiar su propia contraseña** (indicando la actual);
  un **`ADMIN`** puede **resetear** contraseñas, **listar** usuarios y **bloquear/desbloquear** cuentas.
- **Protección del login**: *rate limiting* por usuario + IP (al superar los intentos permitidos en la
  ventana → **429** con `Retry-After`) y **bloqueo automático** de la cuenta tras varios fallos
  consecutivos (login de una cuenta bloqueada → **403**). Todo configurable (ver *Variables de entorno*).
- **Observabilidad y operación**: **Spring Boot Actuator** (`health`/`info` públicos; `metrics` y
  `prometheus` solo ADMIN), **métricas en formato Prometheus**, **logs estructurados en JSON** (perfil
  `prod`) con un `requestId` de correlación por petición, e **imagen Docker** propia con `docker compose`
  que levanta aplicación + base de datos (ver *Observabilidad y operación* y *Cómo ejecutarlo*).

---

## Stack técnico

| Área | Tecnología |
|------|------------|
| Lenguaje / runtime | Java 17 (compila en JDK 21) |
| Framework | Spring Boot 3.3.5 (Web, Data JPA, Validation, Security) |
| Base de datos | PostgreSQL 16 + Flyway |
| Autenticación | JWT (jjwt 0.12) |
| Documentación | springdoc-openapi (Swagger UI) |
| Build | Maven |
| Tests | JUnit 5, Mockito, MockMvc, Testcontainers |
| Observabilidad | Spring Boot Actuator, Micrometer (Prometheus), logs JSON (logstash-logback-encoder) |
| Empaquetado | Dockerfile multi-stage + Docker Compose |

**Arquitectura:** monolito modular. Paquete base `com.reuniones.salareserva` con los módulos
`auth`, `salas`, `reservas` y `shared` (configuración, manejo de errores, DTOs comunes).

---

## Requisitos previos

- **JDK 17+** (probado con JDK 21).
- **Maven 3.9+** (o el wrapper del sistema).
- **Docker** (para la base de datos y para los tests de integración).

---

## Cómo ejecutarlo

### Opción A — Todo con Docker (app + base de datos)

Construye la imagen de la aplicación y la levanta junto a PostgreSQL con un solo comando:

```bash
docker compose up --build
```

La app arranca con el perfil `prod` (logs en JSON) y queda en `http://localhost:8080`; la BD queda
sana antes de arrancar la aplicación (`depends_on: condition: service_healthy`).

### Opción B — App local + base de datos en Docker

**1. Levantar la base de datos**

```bash
docker compose up -d db
```

Esto inicia PostgreSQL 16 en `127.0.0.1:5439` (base `sala_reserva`, usuario/clave `sala`/`sala`).
Flyway crea el esquema y los datos semilla al arrancar la aplicación.

**2. Ejecutar la aplicación**

```bash
mvn spring-boot:run
```

La API queda en `http://localhost:8080` (perfil por defecto: logs legibles para humanos).

### Documentación interactiva (Swagger UI)

```
http://localhost:8080/swagger-ui.html
```

El botón **Authorize** permite pegar el token JWT (`Bearer`) para probar los endpoints protegidos.

### Usuario semilla

Para autenticarse desde el primer arranque:

| Usuario | Contraseña |
|---------|------------|
| `admin` | `admin123` |

---

## Variables de entorno

La configuración tiene valores por defecto para desarrollo local; se pueden sobrescribir:

| Variable | Por defecto | Descripción |
|----------|-------------|-------------|
| `SPRING_PROFILES_ACTIVE` | *(ninguno)* | Perfil activo. `prod` activa logs en JSON (lo usa `docker compose`) |
| `DB_URL` | `jdbc:postgresql://localhost:5439/sala_reserva` | URL JDBC |
| `DB_USER` / `DB_PASSWORD` | `sala` / `sala` | Credenciales de BD |
| `SERVER_PORT` | `8080` | Puerto HTTP |
| `JWT_SECRET` | *(valor de desarrollo)* | Secreto HMAC (mín. 32 bytes). **Cambiar en producción** |
| `JWT_EXPIRATION_MS` | `900000` | Validez del *access token* (15 min) |
| `JWT_REFRESH_EXPIRATION_MS` | `604800000` | Validez del *refresh token* (7 días) |
| `RESERVAS_HORA_APERTURA` | `09:00` | Hora mínima de inicio de una reserva |
| `RESERVAS_HORA_CIERRE` | `18:00` | Hora máxima de fin de una reserva |
| `RESERVAS_DURACION_MAXIMA` | `PT4H` | Duración máxima de una reserva (ISO-8601) |
| `RESERVAS_ZONA_HORARIA` | `America/Sao_Paulo` | Zona por defecto del filtro por fecha (IANA zone id) |
| `LOGIN_MAX_INTENTOS` | `5` | Fallos consecutivos por usuario antes del bloqueo automático de la cuenta |
| `LOGIN_RATE_LIMIT_INTENTOS` | `5` | Fallos permitidos por usuario + IP dentro de la ventana antes del 429 |
| `LOGIN_RATE_LIMIT_VENTANA` | `PT15M` | Ventana del *rate limiting* (ISO-8601, 15 min) |

---

## Endpoints

| Método | Ruta | Auth | Descripción |
|--------|------|------|-------------|
| POST | `/api/auth/register` | Público | Registra un usuario (siempre rol `USER`) |
| POST | `/api/auth/login` | Público | *access token* + *refresh token* (429 si supera el *rate limit*, 403 si la cuenta está bloqueada) |
| POST | `/api/auth/refresh` | Público | Nuevo *access token* a partir de un *refresh token* |
| GET | `/api/usuarios` | **JWT (ADMIN)** | Lista los usuarios (paginado) |
| PUT | `/api/usuarios/me/password` | **JWT** | Cambia la propia contraseña (exige la actual) |
| PUT | `/api/usuarios/{id}/password` | **JWT (ADMIN)** | Restablece la contraseña de un usuario |
| PUT | `/api/usuarios/{id}/bloquear` | **JWT (ADMIN)** | Bloquea una cuenta |
| PUT | `/api/usuarios/{id}/desbloquear` | **JWT (ADMIN)** | Desbloquea una cuenta |
| POST | `/api/salas` | **JWT (ADMIN)** | Crea una sala |
| GET | `/api/salas` | Público | Lista las salas |
| POST | `/api/reservas` | **JWT** | Crea una reserva (409 si hay solape) |
| GET | `/api/reservas` | Público | Lista reservas con filtros y paginación |
| DELETE | `/api/reservas/{id}` | **JWT** | Cancela una reserva (borrado lógico) |
| GET | `/actuator/health`, `/actuator/info` | Público | Estado de salud y datos de build |
| GET | `/actuator/metrics`, `/actuator/prometheus` | **JWT (ADMIN)** | Métricas (incl. formato Prometheus) |

**Filtros de `GET /api/reservas`** (todos opcionales, se combinan con AND):

| Parámetro | Descripción |
|-----------|-------------|
| `salaId` | Reservas de una sala |
| `fecha` (`YYYY-MM-DD`) | Día único (reservas que se solapan con ese día) |
| `desde` / `hasta` (`YYYY-MM-DD`) | Rango de días, ambos inclusive |
| `responsable` | Contiene, sin distinguir mayúsculas |
| `estado` | `ACTIVA` o `CANCELADA` |
| `zona` | IANA zone id para interpretar `fecha`/`desde`/`hasta` (p. ej. `America/Sao_Paulo`); por defecto la zona configurada |
| `page` / `size` | Paginación |
| `sort` | Orden por `id`, `inicio`, `fin`, `responsable` o `estado` (p. ej. `sort=responsable,asc`) |

Un `estado` o una `zona` inválidos, o un campo de `sort` no permitido, devuelven **400**.

### Ejemplos con `curl`

```bash
# 1) Login -> token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | jq -r .token)

# 2) Crear una sala (requiere JWT)
curl -X POST http://localhost:8080/api/salas \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"nombre":"Sala Norte","ubicacion":"Piso 1","capacidad":8}'

# 3) Crear una reserva (requiere JWT)
curl -X POST http://localhost:8080/api/reservas \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"salaId":1,"responsable":"Ana","inicio":"2026-12-01T10:00:00Z","fin":"2026-12-01T11:00:00Z"}'

# 4) Listar reservas (público) con filtros y paginación
curl "http://localhost:8080/api/reservas?salaId=1&fecha=2026-12-01&page=0&size=10"

# 5) Cancelar una reserva (requiere JWT)
curl -X DELETE http://localhost:8080/api/reservas/1 -H "Authorization: Bearer $TOKEN"

# 6) Renovar el access token con el refresh token (el login lo devuelve en "refreshToken")
REFRESH=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | jq -r .refreshToken)
curl -X POST http://localhost:8080/api/auth/refresh \
  -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH\"}"
```

---

## Modelo de datos

- **usuarios** — `id`, `username` (único), `password` (hash BCrypt), `rol` (`ADMIN`/`USER`),
  `activo` (bloqueo de cuenta), `created_at`.
- **salas** — `id`, `nombre` (único), `ubicacion`, `capacidad`, `activa`, `created_at`.
- **reservas** — `id`, `sala_id` (FK), `responsable`, `inicio`, `fin`, `estado`
  (`ACTIVA`/`CANCELADA`), `created_at`.
- **refresh_tokens** — `id`, `token` (único, opaco), `usuario_id` (FK), `expira_en`, `revocado`,
  `created_at`.

**Regla de solape:** dos reservas `ACTIVA` de la misma sala no pueden solaparse. Se garantiza en
dos niveles: validación en el servicio (respuesta 409 clara) y una *exclusion constraint* de
PostgreSQL (`EXCLUDE USING gist` sobre `tstzrange`) como red de seguridad ante concurrencia. El
intervalo es `[inicio, fin)`: una reserva que termina justo cuando otra empieza **no** se solapa.

---

## Observabilidad y operación

### Actuator y métricas

- **`GET /actuator/health`** e **`/actuator/info`** son **públicos** (pensados para el *healthcheck*
  del balanceador/orquestador y el monitoreo). `health` solo muestra el detalle por componentes a un
  `ADMIN` autenticado; de forma anónima devuelve únicamente el estado (`UP`/`DOWN`).
- **`GET /actuator/metrics`** y **`GET /actuator/prometheus`** requieren **JWT con rol `ADMIN`**.
  `prometheus` expone las métricas en el formato que *scrapea* Prometheus (listo para Grafana).

```bash
# Health (público)
curl http://localhost:8080/actuator/health

# Métricas Prometheus (requiere token de ADMIN)
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/actuator/prometheus
```

### Logs estructurados

En el perfil **`prod`** los logs se emiten en **JSON** (una línea por evento, lista para indexar en
ELK/Loki/CloudWatch); en desarrollo se mantienen legibles para humanos. Cada petición recibe un
identificador de correlación **`requestId`**, visible en la cabecera de respuesta `X-Request-Id` y
en cada línea de log de esa petición (se respeta un `X-Request-Id` entrante si el cliente lo envía).

### Docker

El `Dockerfile` es *multi-stage*: compila con Maven, extrae el jar en **capas** (mejor cacheo) y lo
ejecuta sobre una imagen `eclipse-temurin:21-jre-alpine` con un **usuario no-root** y un `HEALTHCHECK`
contra `/actuator/health`.

```bash
docker build -t sala-reserva:latest .   # construir solo la imagen
docker compose up --build                # app + base de datos juntas
```

---

## Tests

```bash
mvn test
```

- **Unitarios** (JUnit 5 + Mockito): lógica de reservas (reglas de negocio y casos borde) y del
  servicio JWT.
- **Capa web aislada** (`@WebMvcTest`): controllers de reservas y salas con el servicio mockeado;
  verifican validación de entrada, serialización y el mapeo de excepciones a códigos HTTP
  (400/404/409) vía `ProblemDetail`.
- **Integración** (`@SpringBootTest` + MockMvc): flujo completo de reservas sobre un **PostgreSQL
  real** levantado con **Testcontainers**, con las migraciones Flyway aplicadas; más autorización
  por roles (un `USER` no puede crear salas → 403), el flujo de *refresh token*, el filtro por
  fecha con zona horaria y la **gestión de usuarios** (cambio de contraseña, bloqueo manual/automático
  y *rate limiting* del login → 429).
- **Concurrencia**: varios hilos crean a la vez una reserva del mismo horario y solo una triunfa;
  el resto recibe 409, garantizado por la *exclusion constraint* de PostgreSQL.

> Los tests de integración requieren **Docker en ejecución**. El proyecto fija la versión de la
> API de Docker (`api.version=1.44` vía Surefire) para ser compatible con Docker Engine 29+.

---

## Decisiones tomadas

- **Arquitectura monolito modular.** Para el alcance del ejercicio, separar por módulos de negocio
  (`auth`, `salas`, `reservas`, `shared`) aporta límites claros y testabilidad sin el costo de una
  arquitectura hexagonal o de microservicios, que serían sobreingeniería aquí.
- **Control del solape en dos niveles.** La validación en el servicio devuelve un 409 claro en el
  flujo normal; la *exclusion constraint* en la base de datos garantiza la integridad incluso ante
  escrituras concurrentes. El uso de `tstzrange` con límite `[inicio, fin)` define sin ambigüedad
  que las reservas contiguas no se solapan.
- **Cancelación como borrado lógico** (`estado = CANCELADA`). Preserva el historial y las reservas
  canceladas dejan de bloquear el horario.
- **`responsable` como texto libre.** Es un dato de la reserva, independiente del usuario que la
  crea, lo que permite reservar en nombre de terceros.
- **Autenticación JWT stateless** con usuarios en base de datos y contraseñas con BCrypt. Las
  consultas (GET) son públicas; crear y cancelar requieren token. Se exponen `register` y `login`.
- **Autorización por roles.** El rol se modela como enum (`ADMIN`/`USER`) y crear salas exige
  `ADMIN`. El registro público crea **siempre** `USER`: los administradores se aprovisionan por
  semilla/migración, no desde un endpoint abierto, para evitar la escalada de privilegios.
- **Refresh tokens opacos y persistidos.** El *access token* es corto (15 min) y el *refresh
  token* es un valor opaco guardado en base de datos (no un JWT), lo que permite **revocarlo**.
  Así se acorta la ventana de un token robado sin obligar al usuario a re-autenticarse a menudo.
- **Reglas de negocio de la reserva** validadas en el servicio y devueltas como **400**
  (`ProblemDetail`): sala activa, no reservar en el pasado, duración máxima y horario permitido sin
  cruzar la medianoche. Los límites se externalizan en configuración (`app.reservas`) en lugar de
  codificarse, para ajustarlos por entorno. El horario se evalúa sobre la **hora local del offset
  enviado** en la petición, de modo que no depende de la zona horaria del servidor.
- **Zona horaria explícita en el filtro por fecha.** En lugar de interpretar el día en UTC
  codificado, `GET /api/reservas` acepta `zona` (IANA zone id) y, si falta, usa una zona por
  defecto configurable. El cálculo del rango del día usa `ZonedDateTime` (sumando un día sobre el
  inicio), de modo que respeta cambios de horario de verano; una zona inválida devuelve **400**.
- **Filtros dinámicos y orden seguro.** Los filtros del listado se componen con **JPA
  Specifications** (null-safe, encadenables). El orden (`sort`) se restringe a una **lista blanca**
  de campos: un campo no permitido devuelve **400** en lugar de un 500, y no se exponen columnas
  internas como el hash de contraseña.
- **Gestión de usuarios y protección del login.** El cambio de contraseña propia exige la
  **contraseña actual** (y que la nueva sea distinta); el reseteo, el listado y el bloqueo son solo
  de `ADMIN`. El bloqueo es una columna `activo`: una cuenta bloqueada no puede autenticarse y un JWT
  ya emitido deja de valer. El *rate limiting* y el conteo de intentos se mantienen **en memoria**
  (suficiente para un monolito de una instancia; en multi-instancia se movería a Redis), cuentan solo
  **fallos** (un login correcto los reinicia) y son dos capas complementarias: el *rate limiting* por
  usuario + IP frena ráfagas desde un origen (429), y el bloqueo automático por usuario protege una
  cuenta concreta ante intentos distribuidos (403). Los umbrales son configurables.
- **Observabilidad lista para producción.** Actuator expone `health`/`info` en abierto (los necesita
  el orquestador) pero deja `metrics`/`prometheus` tras rol `ADMIN`, para no filtrar datos internos.
  Los logs son JSON **solo en `prod`** (en local estorbaría la legibilidad), y cada petición lleva un
  `requestId` de correlación: sin él, los logs estructurados pierden casi toda su utilidad para
  diagnosticar. La imagen Docker es *multi-stage*, por capas y sin root, por tamaño y seguridad.
- **Esquema gobernado por Flyway** (`ddl-auto=validate`): la base de datos es la fuente de verdad
  del esquema y Hibernate solo valida el mapeo.
- **Errores consistentes** con `ProblemDetail` (RFC-7807) y un manejador centralizado; los errores
  de validación detallan el campo afectado.
- **Filtros dinámicos con JPA Specifications** y una respuesta de paginación propia
  (`PaginaResponse`) para no acoplar la API a la serialización interna de Spring Data.
- **Puerto 5439 para PostgreSQL**, para no colisionar con otras instancias de Postgres del entorno.

---

## Qué haría con más tiempo

- **Autorización por roles aún más fina** y *rotación de refresh tokens* con endpoint de *logout*
  (la base —roles `ADMIN`/`USER` y refresh tokens revocables— ya está implementada; ver
  *Funcionalidad* y *Decisiones tomadas*).
- **Más reglas de negocio**: sobre la base ya implementada (pasado, duración máxima, horario
  permitido y sala activa — ver *Funcionalidad*), añadir días no laborables/festivos, antelación
  mínima o máxima para reservar.
- **Aún más cobertura de pruebas**: sobre la base ya añadida (`@WebMvcTest`, casos borde y
  concurrencia — ver *Tests*), tests de contrato de la API y pruebas de carga/rendimiento.
- **Más filtros del listado** (ya implementados responsable, estado y rango de fechas; ver
  *Funcionalidad*): p. ej. búsqueda combinada por texto libre o filtros guardados por usuario.
- **Operación avanzada**: sobre la base ya implementada (Actuator, métricas Prometheus, logs JSON y
  `Dockerfile` + Compose — ver *Observabilidad y operación*), añadir un pipeline de **CI/CD** (GitHub
  Actions), *tracing* distribuido (OpenTelemetry) y *dashboards* de Grafana.
- **Gestión de usuarios más completa**: sobre la base ya implementada (cambio/reseteo de contraseña,
  bloqueo manual/automático y *rate limiting* del login — ver *Funcionalidad*), añadir recuperación de
  contraseña por email, auditoría de accesos y un almacén distribuido (Redis) para el *rate limiting*
  en despliegues multi-instancia.

---

## Cómo usé la IA

Trabajé con **Claude (Claude Code)** como asistente de desarrollo, bajo una metodología de *Spec
Driven Development* y un flujo por tareas: cada tarea terminaba con un reporte y mi confirmación
antes de continuar; los *merge* a `develop` y los *push* los controlé yo.

**Qué le pedí.** Que primero generara los documentos de gobierno del proyecto (`CLAUDE.md`,
`PLAN.md`, `ESTADO.md`, `Memory.md`) y luego implementara la API en tareas incrementales
(bootstrap, esquema de BD, seguridad, salas, reservas, tests y documentación), siguiendo buenas
prácticas y sin inventar: ante dudas, debía consultarme.

**Qué acepté.** La propuesta de arquitectura modular, el modelo de datos con la *exclusion
constraint* para el solape, el diseño de seguridad JWT, el uso de JPA Specifications para los
filtros y la estrategia de pruebas (unitarias + integración con Testcontainers). También tomé como
válidas sus verificaciones de cada tarea (arranque real de la aplicación y pruebas con `curl`).

**Qué corregí o definí yo.** Tomé las decisiones de negocio cuando me consultó (incluir `register`,
`responsable` como texto libre, cancelación lógica). Le indiqué revisar los contenedores Docker
existentes y elegir un puerto libre (5439) en lugar del 5432 habitual. Mantuve bajo mi control la
estrategia de ramas (git-flow, `task-<n>-<nombre>`), los *merge* y los *push*. Revisé y validé cada
reporte antes de avanzar, incluida la resolución de un problema de compatibilidad entre
Testcontainers y Docker Engine 29 (ajuste de la versión de la API de Docker).
