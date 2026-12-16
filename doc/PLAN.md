# PLAN.md — API REST Reserva de Salas de Reuniones

> Especificación y plan de ejecución (Spec Driven Development).
> Última actualización: 2026-12-15.

## Objetivo
API REST (Java 17 + Spring Boot) para reservar salas de reuniones, con PostgreSQL + Flyway,
autenticación JWT, documentación Swagger, tests (incl. integración MockMvc) y README.

## Requisitos funcionales (del enunciado)
1. Crear y listar salas. Crear, listar y cancelar reservas. Cada reserva tiene sala,
   responsable, inicio y fin.
2. Si la sala ya está ocupada en ese horario → **409**. Validación de datos con **400** claros.
3. Listado de reservas con filtro por **sala** y por **fecha**, con **paginación**.
4. **PostgreSQL** con migraciones (**Flyway**).
5. Endpoints que **crean o cancelan** requieren **JWT**; los de **consulta no**.
6. Al menos **3 tests**, uno de ellos de **integración (MockMvc)**.
7. **README** con: cómo ejecutarlo.

## Requisitos no funcionales
- Arquitectura **Monolito Modular**. Buenas prácticas y calidad de código.
- Documentación con **Swagger/OpenAPI**.
- Estructura de base de datos derivada del dominio (ver `Memory.md`).

## Modelo de datos (resumen; detalle en `Memory.md`)
- `usuarios(id, username*, password, rol, created_at)`
- `salas(id, nombre*, ubicacion, capacidad, activa, created_at)`
- `reservas(id, sala_id→salas, responsable, inicio, fin, estado, created_at)`
  - `CHECK (fin > inicio)`; solape bloqueado en servicio (409) y por *exclusion constraint* en BD.

## Endpoints
| Método | Ruta | Auth | Resultado |
|---|---|---|---|
| POST | `/api/auth/register` | público | 201 crea usuario |
| POST | `/api/auth/login` | público | 200 + JWT (429 si se supera el rate limit, 403 si la cuenta está bloqueada) |
| POST | `/api/auth/refresh` | público | 200 + nuevo access token |
| GET | `/api/usuarios` | JWT (ADMIN) | 200 lista paginada |
| PUT | `/api/usuarios/me/password` | JWT | 204 (cambia la propia contraseña) |
| PUT | `/api/usuarios/{id}/password` | JWT (ADMIN) | 204 (reseteo) |
| PUT | `/api/usuarios/{id}/bloquear` | JWT (ADMIN) | 200 (activo=false) |
| PUT | `/api/usuarios/{id}/desbloquear` | JWT (ADMIN) | 200 (activo=true) |
| POST | `/api/salas` | JWT (ADMIN) | 201 / 400 |
| GET | `/api/salas` | público | 200 lista |
| POST | `/api/reservas` | JWT | 201 / 400 / 409 |
| GET | `/api/reservas` | público | 200 paginado + filtros `salaId`, `fecha` |
| DELETE | `/api/reservas/{id}` | JWT | 204 (borrado lógico → CANCELADA) |
| GET | `/actuator/health`, `/actuator/info` | público | Estado y datos de build |
| GET | `/actuator/metrics`, `/actuator/prometheus` | JWT (ADMIN) | Métricas (Prometheus) |

## Secuencia de tareas
Cada tarea se desarrolla en su rama `task-<n>-<nombre>` (desde `develop`), termina con un
**reporte** y **espera confirmación** antes de continuar.

- **Task 0 — Spec/SDD** *(rama `feature/analyse_project`)*: crear `CLAUDE.md`, `PLAN.md`,
  `ESTADO.md`, `Memory.md`.
- **Task 1 — `task-1-bootstrap`**: estructura Maven, `pom.xml`, `application.yml`,
  `docker-compose.yml` (Postgres), clase main, `OpenApiConfig`.
- **Task 2 — `task-2-esquema-bd`**: Flyway `V1__init.sql` (tablas + constraints/solape),
  `V2__seed.sql` (usuario semilla).
- **Task 3 — `task-3-seguridad-jwt`**: módulo `auth` (register, login), `JwtService`,
  `JwtAuthFilter`, `SecurityConfig`.
- **Task 4 — `task-4-salas`**: módulo `salas` (crear + listar).
- **Task 5 — `task-5-reservas`**: módulo `reservas` (crear con 409, cancelar lógico, listar con
  filtros + paginación, validaciones 400).
- **Task 6 — `task-6-tests`**: ≥3 tests, incl. integración MockMvc.
- **Task 7 — `task-7-readme`**: README completo (req. 7).

### Mejoras posteriores al alcance base
- **Task 8 — `feature/task-8-roles-refresh-tokens`**: autorización por roles (`ADMIN`/`USER`;
  crear salas exige `ADMIN`) y refresh tokens opacos/persistidos/revocables (`POST /api/auth/refresh`).
- **Task 9 — `task-9-reglas-negocio-reservas`**: reglas de negocio al crear reserva (sala activa,
  no reservar en el pasado, duración máxima 4 h, horario permitido 09:00–18:00 sin cruzar medianoche);
  todas devuelven 400. Límites configurables en `app.reservas`.
- **Task 10 — `feature/task-10`**: zona horaria explícita en el filtro por fecha. `GET /api/reservas`
  acepta `zona` (IANA zone id); sin `zona` usa la zona por defecto configurable
  (`app.reservas.zona-horaria`, default `America/Sao_Paulo`). Zona inválida → 400.
- **Task 11 — `feature/task-11`**: mayor cobertura de pruebas. `@WebMvcTest` de la capa web aislada
  (controllers de reservas y salas), casos borde adicionales y un escenario de concurrencia real
  contra la *exclusion constraint* (solo una reserva simultánea triunfa). 41 tests en total.
- **Task 12 — `feature/task-12`**: filtros y orden adicionales en `GET /api/reservas`. Filtros por
  `responsable` (contiene), `estado` y rango `desde`/`hasta` (fechas en la `zona`); orden por
  `id`/`inicio`/`fin`/`responsable`/`estado` con lista blanca. 46 tests en total.
- **Task 13 — `feature/task-13`**: gestión de usuarios y protección del login. Módulo de usuarios
  (`/api/usuarios`): cambio de contraseña propia (exige la actual) y reseteo por ADMIN; bloqueo
  manual/desbloqueo por ADMIN (columna `activo`, migración `V4`). Login endurecido: *rate limiting*
  por usuario+IP (5/15 min → 429) y bloqueo automático de la cuenta tras 5 fallos consecutivos
  (→ 403). Parámetros en `app.seguridad.login`. 73 tests en total.
- **Task 14 — `feature/task-14`**: observabilidad y operación. Spring Boot Actuator
  (`/actuator/health` e `/info` públicos; `metrics` y `prometheus` solo ADMIN), métricas en formato
  Prometheus (Micrometer), logs estructurados en JSON bajo el perfil `prod` (logstash-logback-encoder)
  con `requestId` de correlación, y empaquetado Docker: `Dockerfile` multi-stage (no-root, layered
  jars) + servicio `app` en `docker-compose`. Sin tests nuevos (infraestructura); 73 tests en total.
- **Task 15 — `feature/task-15`**: fix de concurrencia. Bajo alta carga, un *deadlock* de Postgres
  (`40P01` → `CannotAcquireLockException`) podía sustituir a la violación de la *exclusion constraint*
  (`23P01`) y salir como **500**. `ReservaService.crear` ahora traduce también ese caso a
  `SolapeReservaException` (**409**), lo que además estabiliza `ReservaConcurrenciaIntegrationTest`
  (antes *flaky*). Sin tests nuevos; 73 tests en total.
- **Task 16 — `feature/task-16-sala-front`**: **frontend** `sala-front/` (React 19 + TS, Vite, Tailwind v4,
  Redux Toolkit, TanStack Query, React Router). Entrega por etapas: **A** (scaffold + login/registro +
  auth/routing por rol, hecha), **B** (salas: carrusel USER + reservar / tabla ADMIN + crear sala, hecha),
  **C** (reservas, solo ADMIN), **D** (usuarios, solo ADMIN). Requirió un pequeño cambio de backend: exponer el `rol` en `AuthResponse`
  y como claim del JWT (la autorización del servidor no cambia). Dev vía proxy de Vite `/api → :8080`.

## Verificación end-to-end
```bash
docker compose up -d db
mvn clean verify
mvn spring-boot:run
# Swagger UI: http://localhost:8080/swagger-ui.html
```
Flujo: register → login (token) → crear sala → crear reserva (201) → reserva solapada (409) →
listar con filtros/paginación → cancelar (204) → la cancelada aparece como `CANCELADA`.
