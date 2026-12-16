# ESTADO.md — Tablero de progreso

> Estado de cada tarea del proyecto. Se actualiza al cerrar cada tarea.
> Última actualización: 2026-12-16.

Leyenda: ⬜ Pendiente · 🟦 En progreso · ✅ Hecha (confirmada por el usuario)

| # | Tarea | Rama | Estado | Confirmada |
|---|-------|------|--------|------------|
| 0 | Spec/SDD (CLAUDE, PLAN, ESTADO, Memory) | `feature/analyse_project` | ✅ Hecha | Sí |
| 1 | Bootstrap del proyecto | `task-1-bootstrap` | ✅ Hecha | Sí (mergeado a develop) |
| 2 | Esquema BD + Flyway | `task-2-esquema-bd` | ✅ Hecha | Sí (mergeado a develop) |
| 3 | Seguridad JWT + Auth (login/register) | `task-3-seguridad-jwt` | ✅ Hecha | Sí (mergeado a develop) |
| 4 | Módulo Salas (crear/listar) | `task-4-salas` | ✅ Hecha | Sí (mergeado a develop) |
| 5 | Módulo Reservas (crear/cancelar/listar) | `task-5-reservas` | ✅ Hecha | Sí (mergeado a develop) |
| 6 | Tests (≥3, incl. integración MockMvc) | `task-6-tests` | ✅ Hecha | Sí (mergeado a develop) |
| 7 | README + documentación | `task-7-readme` | ✅ Hecha | Sí (mergeado a develop) |
| 8 | Mejora: Autorización por roles (ADMIN) + Refresh tokens | `feature/task-8-roles-refresh-tokens` | ✅ Hecha | Pendiente (commit/push por el usuario) |
| 9 | Mejora: Reglas de negocio de reservas (pasado, duración máx., horario, sala activa) | `task-9-reglas-negocio-reservas` | ✅ Hecha | Pendiente (confirmación/push por el usuario) |
| 10 | Mejora: Zona horaria explícita en el filtro por fecha | `feature/task-10` | ✅ Hecha | Pendiente (confirmación/push por el usuario) |
| 11 | Mejora: Mayor cobertura de pruebas (@WebMvcTest, casos borde, concurrencia) | `feature/task-11` | ✅ Hecha | Pendiente (confirmación/push por el usuario) |
| 12 | Mejora: Filtros y orden adicionales (responsable, estado, rango de fechas) | `feature/task-12` | ✅ Hecha | Pendiente (confirmación/push por el usuario) |
| 13 | Mejora: Gestión de usuarios (cambio de contraseña, bloqueo) + rate limiting del login | `feature/task-13` | ✅ Hecha | Pendiente (confirmación/push por el usuario) |
| 14 | Mejora: Observabilidad y operación (Actuator, métricas Prometheus, logs JSON, Dockerfile) | `feature/task-14` | ✅ Hecha | Pendiente (confirmación/push por el usuario) |
| 15 | Fix: Traducir el deadlock de concurrencia (40P01) a 409 en `ReservaService.crear` | `feature/task-15` | ✅ Hecha | Sí (commit `cbf7efa`, PR #3) |
| 16 | Front `sala-front` (React+TS). A: auth/routing. B: salas (carrusel USER + reservar / tabla ADMIN + crear) | `feature/task-16-sala-front` | 🟦 En progreso (A, B hechas; faltan C, D) | Pendiente (confirmación/push por el usuario) |

## Bitácora
- **2026-11-24** — Inicio del proyecto. Lectura de `promt_init.txt`, confirmación de decisiones
  de diseño (arquitectura modular, auth con login+register, responsable como texto libre,
  cancelación lógica). Creación de archivos de gobierno SDD (Task 0). **Task 0 aprobada.**
- **2026-11-24** — Task 1 (bootstrap): proyecto Maven + Spring Boot 3.3.5, `pom.xml`,
  `application.yml`, `docker-compose.yml` (Postgres en puerto host **5439**), `OpenApiConfig`.
  Verificado: compila, la app arranca contra Postgres, Swagger UI responde (200) y Flyway
  conecta. Seguridad/JWT diferido a Task 3; Testcontainers a Task 6. **Mergeado a develop (pusheado).**
- **2026-11-24** — Task 2 (esquema BD): migraciones Flyway `V1__init.sql` (tablas `usuarios`,
  `salas`, `reservas` con checks, FK, exclusion constraint de solape + `btree_gist`, índice) y
  `V2__seed.sql` (usuario `admin`). Verificado contra Postgres: migraciones aplican, solape
  bloqueado, reserva contigua permitida, rango inválido rechazado. **Mergeado a develop (pusheado).**
- **2026-11-24** — Task 3 (seguridad JWT): módulo `auth` (entidad `Usuario`, repo,
  `JwtService`, `JwtAuthenticationFilter`, `UsuarioDetailsService`, `AuthService`,
  `AuthController` con `/register` y `/login`, DTOs), `SecurityConfig` (stateless, rutas
  públicas vs protegidas, 401/403 JSON), `GlobalExceptionHandler` (400/401/409) y esquema
  Bearer en Swagger. Deps añadidas: spring-boot-starter-security, jjwt 0.12.6. Verificado:
  login admin 200+token, register 201, duplicado 409, credenciales malas 401, validación 400,
  ruta protegida sin token 401 / con token 404 / token inválido 401, GET público no bloqueado.
  **Mergeado a develop (pusheado).**
- **2026-11-24** — Task 4 (módulo salas): entidad `Sala`, `SalaRepository`, `SalaService`,
  `SalaController` (`POST /api/salas` protegido, `GET /api/salas` público), DTOs
  (`CrearSalaRequest`, `SalaResponse`) y excepción `SalaYaExisteException` (409). Verificado:
  POST sin token 401 / con token 201, duplicado 409, validación 400, GET público 200 ordenado
  por nombre. **Mergeado a develop (pusheado).**
- **2026-11-24** — Task 5 (módulo reservas): entidad `Reserva` + enum `EstadoReserva`,
  `ReservaRepository` (`existeSolape`, `JpaSpecificationExecutor`), `ReservaSpecifications`
  (filtros sala/fecha), `ReservaService`, `ReservaController` (`POST` y `DELETE` protegidos,
  `GET` público paginado), DTOs (`CrearReservaRequest`, `ReservaResponse`,
  `shared/dto/PaginaResponse`) y excepciones `RecursoNoEncontradoException` (404),
  `SolapeReservaException` (409), `ReglaNegocioException` (400). Verificado: crear 201,
  sin token 401, solape 409, contigua 201, otra sala 201, fin<inicio 400, sala inexistente 404,
  validación 400; listado con filtros sala/fecha y paginación; cancelar 204 (lógico, libera
  horario) / sin token 401 / inexistente 404; cancelada visible como CANCELADA.
  **Mergeado a develop (pusheado).**
- **2026-11-24** — Task 6 (tests): 14 tests en verde. `JwtServiceTest` (4) y `ReservaServiceTest`
  (6, Mockito) unitarios; `ReservaIntegrationTest` (4, **MockMvc + Testcontainers Postgres**)
  cubre el flujo completo (login, crear sala, crear reserva, solape 409, listar, cancelar y
  re-reservar), 401 sin token, GET público y 400 de validación. Fix de compatibilidad Docker 29:
  `api.version=1.44` vía Surefire (docker-java por defecto pedía API 1.32, rechazada por el
  daemon). **Mergeado a develop (pusheado).**
- **2026-11-24** — Task 7 (README): documentación completa del proyecto en `README.md`: cómo
  ejecutarlo (Docker + Maven + Swagger), variables de entorno, tabla de endpoints, ejemplos
  `curl`, modelo de datos y regla de solape, cómo correr los tests, y las secciones dirigidas al
  evaluador en primera persona (decisiones tomadas, qué haría con más tiempo y cómo usé la IA).
  **Mergeado a develop (pusheado). Proyecto completo en GitHub.**
- **2026-12-09** — Task 8 (mejora: roles + refresh tokens), dos de los puntos de "qué haría con
  más tiempo". **Autorización por roles**: `rol` migra de `String` a enum `RolUsuario`
  (`ADMIN`/`USER`, `@Enumerated(STRING)`); `POST /api/salas` exige `hasRole("ADMIN")` en
  `SecurityConfig`; `register` crea **siempre** `USER` y `RegisterRequest` queda solo con
  `username`+`password` (sin auto-asignación de rol desde el endpoint público). **Refresh
  tokens**: migración `V3__refresh_token.sql` (tabla `refresh_tokens`), entidad `RefreshToken`,
  `RefreshTokenRepository`, `RefreshTokenService` (crear/validar/revocar; token opaco UUID,
  persistido y revocable), `AuthResponse` ampliado con `refreshToken`, nuevo endpoint público
  `POST /api/auth/refresh`, access token a 15 min y refresh a 7 días (`JwtProperties`). Tests:
  `AuthMejorasIntegrationTest` (3: USER→403 al crear sala, flujo login→refresh→token válido,
  refresh inválido→400). **Suite completa: 17 tests en verde.** Verificado con `mvn test`
  (Testcontainers Postgres). **Commit y push pendientes (los realiza el usuario).**
- **2026-12-13** — Task 9 (mejora: reglas de negocio de reservas), otro punto de "qué haría con
  más tiempo". Cuatro validaciones nuevas en `ReservaService.crear(...)`, todas HTTP **400** vía
  `ReglaNegocioException`: (1) **sala activa** (`activa=false` -> 400); (2) **no reservar en el
  pasado** (`inicio` anterior a `now`); (3) **duración máxima** (4 h); (4) **horario permitido**
  (09:00-18:00, hora local del offset enviado) y la reserva **no cruza la medianoche** (mismo día).
  Límites externalizados en `ReglasReservaProperties` (`app.reservas`: `hora-apertura`,
  `hora-cierre`, `duracion-maxima`) con defaults en `application.yml` (mismo patrón que
  `JwtProperties`). Tests: +4 unitarios en `ReservaServiceTest` (sala inactiva, pasado, duración,
  horario) y +1 de integración (`crearReservaEnPasadoDevuelve400`); además se migraron las fechas
  fijas de los tests (`2026-12-01`, ya pasadas) a **fechas dinámicas a futuro** para no chocar con
  la nueva regla. **Suite completa: 22 tests en verde.** Verificado con `mvn test` (Testcontainers
  Postgres). **Confirmación, commit y push pendientes (los realiza el usuario).**
- **2026-12-14** — Task 10 (mejora: zona horaria explícita en el filtro por fecha). `GET
  /api/reservas` acepta un parámetro opcional **`zona`** (IANA zone id, p. ej. `America/Sao_Paulo`,
  `Asia/Tokyo`, o un offset como `-03:00`/`UTC`) que determina en qué zona se interpreta el día de
  `fecha`. Si no se envía, se usa una **zona por defecto configurable** (`app.reservas.zona-horaria`,
  env `RESERVAS_ZONA_HORARIA`, default **`America/Sao_Paulo`** — Brasil/Brasília). Una zona inválida
  → **400** (`ReglaNegocioException`). `ReservaSpecifications.enFecha(fecha, zona)` calcula el día
  con `ZonedDateTime` (`atStartOfDay(zona)` y `+1 día`), lo que respeta cambios de horario de verano.
  Tests: +1 unitario (zona inválida → 400) y +2 de integración (el filtro respeta la zona: una
  reserva a las 17:00Z cae en distinto día según `UTC` vs `Asia/Tokyo`; y zona inválida → 400).
  **Suite completa: 25 tests en verde.** Verificado con `mvn test` (Testcontainers Postgres).
  **Confirmación, commit y push pendientes (los realiza el usuario).**
- **2026-12-14** — Task 11 (mejora: mayor cobertura de pruebas). Tres frentes: (1) **capa web
  aislada** con `@WebMvcTest` + servicio `@MockBean` y `addFilters=false` — `ReservaControllerWebMvcTest`
  (7: 201, 400 validación con `errores` por campo, 409 solape, 404 sala inexistente, 400 regla de
  negocio, 200 estructura paginada, 400 zona inválida) y `SalaControllerWebMvcTest` (5: 201, 400
  nombre en blanco, 400 capacidad no positiva, 409 duplicado, 200 lista); (2) **casos borde** en
  `ReservaServiceTest` (+3: duración de exactamente 4 h válida, fin exactamente a la hora de cierre
  válido, cruce de medianoche → 400); (3) **concurrencia real** `ReservaConcurrenciaIntegrationTest`
  (8 hilos crean el mismo horario a la vez → exactamente 1 éxito y 7 solapes, garantizado por la
  *exclusion constraint* de Postgres). **Suite completa: 41 tests en verde** (antes 25). Verificado
  con `mvn test` (Testcontainers Postgres). **Confirmación, commit y push pendientes (los realiza el usuario).**
- **2026-12-14** — Task 12 (mejora: filtros y orden adicionales). `GET /api/reservas` suma los
  filtros `responsable` (contiene, case-insensitive, `ILIKE %texto%`), `estado` (`ACTIVA`/`CANCELADA`,
  valor inválido → 400) y rango `desde`/`hasta` (fechas `YYYY-MM-DD` interpretadas en la `zona`,
  ambos extremos inclusive, semántica de intersección como `fecha`). El **orden** (`sort`) acepta
  `id`, `inicio`, `fin`, `responsable`, `estado` con **lista blanca** (campo no permitido → 400).
  Nuevas Specifications (`enRango`, `deResponsable`, `conEstado`) y un record `ReservaFiltro` para
  agrupar los criterios; `ReservaService.listar(ReservaFiltro, Pageable)`. Tests: +2 unitarios
  (estado inválido, orden no permitido) y +3 de integración (filtros combinados responsable/estado/
  rango/orden, estado inválido → 400, orden inválido → 400). **Suite completa: 46 tests en verde.**
  Verificado con `mvn test` (Testcontainers Postgres). **Confirmación, commit y push pendientes (los realiza el usuario).**
- **2026-12-14** — Task 13 (mejora: gestión de usuarios + rate limiting), último punto de "qué haría
  con más tiempo". **Bloqueo de cuentas**: migración `V4__usuarios_activo.sql` (columna `activo`,
  default TRUE) y campo en la entidad `Usuario`; `UsuarioDetailsService` marca `disabled` a las
  cuentas bloqueadas y `JwtAuthenticationFilter` comprueba `isEnabled()` (un JWT vigente deja de valer
  tras el bloqueo). Nuevo `UsuarioController`/`UsuarioService` (`/api/usuarios`): `PUT /me/password`
  (autoservicio, exige la contraseña actual y que la nueva sea distinta), `PUT /{id}/password` (reseteo
  por ADMIN), `PUT /{id}/bloquear` y `PUT /{id}/desbloquear` y `GET` listado (todo salvo `/me/password`
  es solo ADMIN). **Protección del login** en `AuthService.login(request, ip)`: (1) *rate limiting* por
  `usuario+IP` (5 fallos/15 min → **429** con `Retry-After`), (2) cuenta bloqueada → **403**, (3) bloqueo
  automático de la cuenta tras 5 fallos consecutivos (`activo=false`, requiere desbloqueo por ADMIN).
  Estado en memoria (`ControlAccesoLogin`, `ConcurrentHashMap`, apto para monolito de una instancia),
  parámetros en `SeguridadLoginProperties` (`app.seguridad.login`). Nuevas excepciones
  `CuentaBloqueadaException` (403) y `DemasiadosIntentosException` (429). Tests: +27 (unitarios
  `ControlAccesoLoginTest` 6 y `UsuarioServiceTest` 9; web aislada `UsuarioControllerWebMvcTest` 6;
  integración `GestionUsuariosIntegrationTest` 6: cambio de contraseña, actual incorrecta → 400,
  bloqueo/desbloqueo por ADMIN, USER no puede bloquear → 403, rate limiting → 429, bloqueo automático →
  403 + `activo=false`). **Suite completa: 73 tests en verde** (antes 46). Verificado con `mvn test`
  (Testcontainers Postgres). **Confirmación, commit y push pendientes (los realiza el usuario).**
- **2026-12-15** — Task 14 (mejora: observabilidad y operación), último punto de "qué haría con más
  tiempo". **Actuator**: dependencia `spring-boot-starter-actuator`; `/actuator/health` e `/info`
  públicos (health con `show-details: when-authorized`, roles ADMIN), y `metrics`/`prometheus` tras
  rol **ADMIN** (reglas en `SecurityConfig`); `build-info` del plugin de Spring Boot puebla `/info`.
  **Métricas**: `micrometer-registry-prometheus` expone `/actuator/prometheus` (scrapeable), con tag
  `application`. **Logs estructurados**: `logback-spring.xml` con `logstash-logback-encoder` — consola
  legible por defecto y **JSON solo en el perfil `prod`**; un `RequestIdFilter` (MDC `requestId` +
  cabecera `X-Request-Id`) permite correlacionar los logs de una misma petición. **Docker**: `Dockerfile`
  multi-stage (build Maven → extracción de *layered jars* → runtime `eclipse-temurin:21-jre-alpine`,
  usuario no-root, `HEALTHCHECK` contra `/actuator/health`, `JarLauncher`), `.dockerignore`, y servicio
  `app` añadido a `docker-compose.yml` (depende de la BD *healthy*, perfil `prod`, publica 8080). No se
  añadieron tests nuevos (cambios de infraestructura/configuración); **suite sin cambios: 73 tests en
  verde** (verificado con `mvn test`). Mecánica del Dockerfile verificada en el host (jar por capas +
  launcher + `build-info.properties`); el `docker build` completo no cerró dentro del límite de tiempo
  del entorno por la re-descarga de dependencias dentro del contenedor. **Nota**: el test de concurrencia
  de Task 11 es *flaky* (bajo carga, un *deadlock* de Postgres `40P01` puede sustituir al solape `23P01`
  esperado); conviene endurecerlo (traducir también `CannotAcquireLockException` a `SolapeReservaException`)
  — anotado, pendiente de decisión del usuario. **Confirmación, commit y push pendientes (los realiza el usuario).**
- **2026-12-16** — Task 15 (fix: deadlock de concurrencia → 409). Se resuelve la fragilidad anotada en
  Task 14. Bajo alta concurrencia, dos inserciones que compiten por el mismo rango del índice GiST de la
  *exclusion constraint* `excl_reservas_solape` pueden provocar un **interbloqueo** de Postgres (SQLSTATE
  **40P01**) en lugar de la violación directa del constraint (**23P01**); Spring lo mapea a
  `CannotAcquireLockException` (no a `DataIntegrityViolationException`), por lo que hasta ahora el perdedor
  del interbloqueo recibía un **500** en vez del **409** esperado. `ReservaService.crear(...)` ahora captura
  también `CannotAcquireLockException` y la traduce a `SolapeReservaException` (**409**): en este flujo de
  inserción el único punto de contención es ese índice, así que un interbloqueo aquí implica igualmente
  solape. No se añaden tests nuevos (el `ReservaConcurrenciaIntegrationTest` de Task 11 ya cubre justo este
  caso y era el que fallaba de forma intermitente); se actualizó su Javadoc. Verificado: el test de
  concurrencia **pasa 4/4 corridas seguidas** aun con *deadlocks* registrados en el log, y la **suite
  completa queda en 73 tests en verde** (`mvn test`, Testcontainers Postgres).
  **Confirmación, commit y push pendientes (los realiza el usuario).**
- **2026-12-16** — Task 16, **Etapa A del frontend** (`sala-front/`). Nueva SPA en **React 19 + TypeScript
  (Vite 8)** con **Tailwind CSS v4**, **Redux Toolkit** (sesión), **TanStack Query** (estado de servidor)
  y **React Router** (enrutado + guardas por rol). Incluye: login y registro (con auto-login tras
  registrarse), cliente **axios** con *interceptor* que adjunta el token y **refresca en 401**
  (single-flight), persistencia de sesión en `localStorage`, guardas `ProtectedRoute`/`RoleRoute`,
  layout con navbar según rol y placeholders de las vistas de salas/reservas/usuarios (Etapas B/C/D).
  Diseño sobrio ("colores serios"): neutros cálidos + acento teal. En dev, **proxy de Vite** `/api →
  :8080` (sin tocar CORS). **Cambio de backend necesario**: el `rol` no viajaba al cliente, así que
  `AuthResponse` ahora incluye `username` y `rol`, y el JWT lleva un claim `rol` (`JwtService`,
  `AuthService`); la autorización en el servidor sigue basándose en las *authorities*, no en el token.
  Verificado: front `npm run build` (tsc + vite) y `npm run lint` (oxlint) limpios; backend **73 tests
  en verde** tras el cambio de auth. **Confirmación, commit y push pendientes (los realiza el usuario).**
- **2026-12-16** — Task 16, **Etapa B del frontend** (salas). Vista `/salas` que se bifurca por rol:
  **USER** ve un **carrusel estilo airbnb** (`SalasCarousel` + `SalaCard` con scroll-snap y botones) y
  puede **reservar** desde un modal (`ReservaModal`: fecha + franja 09:00–18:00 en slots de 30 min +
  responsable prefijado con su usuario; construye el `OffsetDateTime` con offset local y maneja 409/400
  del backend). **ADMIN** ve una **tabla** de salas (`SalasTable`) y puede **crear sala** (`CrearSalaModal`).
  Capa de datos con **TanStack Query**: `useSalas` (GET público), `useCrearSala` y `useCrearReserva`
  (mutaciones que invalidan sus listados). Nuevos helpers de fecha (`lib/fecha.ts`) y UI reutilizable
  (`Modal`, `Badge`). Estados de carga/error/vacío cubiertos. Verificado: `npm run build` (tsc+vite) y
  `npm run lint` (oxlint) limpios. Pendiente verificación E2E en navegador (no ejecutada en este entorno).
  **Confirmación, commit y push pendientes (los realiza el usuario).**
