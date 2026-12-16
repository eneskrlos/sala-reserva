# Memory.md — Memoria del proyecto

> Decisiones, modelo de datos y aprendizajes que deben persistir entre sesiones.
> Última actualización: 2026-12-16.

## Contexto
- Proyecto greenfield. Repo en GitHub: `git@github.com:eneskrlos/sala-reserva.git`.
- Flujo **git-flow**: `main` (producción), `develop` (integración), features/tasks.
- Rama de análisis/spec: `feature/analyse_project`.
- Entorno: JDK 21 instalado (target Java 17), Maven 3.9.12, Docker 29, git + git-flow.

## Decisiones de arquitectura
- **Monolito Modular**, paquete base `com.reuniones.salareserva`.
- Módulos: `auth`, `salas`, `reservas`, `shared` (config, exception, dto comunes).
- Capas por módulo: Controller → Service → Repository (Spring Data JPA) + entidad + DTOs/mapper.

## Decisiones de negocio
- **responsable**: texto libre (nombre/email) en el body de la reserva.
- **Cancelar reserva**: borrado lógico → `estado = CANCELADA`. No bloquea horario.
- **Estados de reserva**: `ACTIVA`, `CANCELADA`.
- **Solape (HTTP 409)**: misma sala y estado `ACTIVA` con
  `inicio < fin_existente AND fin > inicio_existente`.
- **Auth**: usuarios en BD (semilla con BCrypt). Endpoints `login` y `register` públicos.
  GET públicos; POST/DELETE requieren JWT.
- **Roles** (Task 8): `register` crea **siempre** `USER` (no se elige rol desde el endpoint
  público); los `ADMIN` se crean por semilla/migración. `POST /api/salas` requiere rol `ADMIN`
  (resto de POST/DELETE solo requieren estar autenticado). Un `USER` creando sala → **403**.
- **Refresh tokens** (Task 8): dos tokens. Access token corto (15 min) para cada request; refresh
  token largo (7 días), **opaco** (UUID), **persistido** en BD y **revocable**. `POST
  /api/auth/refresh` (público) devuelve un nuevo access token a partir de un refresh válido.
- **Reglas de negocio de reservas** (Task 9): al crear una reserva, además del solape (409) se
  validan (todas → **400** vía `ReglaNegocioException`): (1) la **sala debe estar activa**;
  (2) **no se reserva en el pasado** (`inicio` ≥ `now`); (3) **duración máxima 4 h**; (4) la franja
  debe estar dentro del **horario permitido 09:00–18:00** y **no cruzar la medianoche** (inicio y
  fin el mismo día). El horario se evalúa sobre la **hora local del offset enviado** (no hay zona
  horaria de servidor). Límites configurables en `app.reservas` (`hora-apertura`, `hora-cierre`,
  `duracion-maxima`).
- **Zona horaria del filtro por fecha** (Task 10): `GET /api/reservas` acepta `zona` (IANA zone id)
  que define en qué zona se interpreta el día de `fecha`. Sin `zona`, se usa la **zona por defecto
  configurable** `app.reservas.zona-horaria` (default **`America/Sao_Paulo`**, Brasil). Zona
  inválida → **400**. Decisión: por defecto en zona de negocio (Brasil), no UTC; el cliente puede
  sobrescribir por petición.
- **Gestión de usuarios + protección del login** (Task 13):
  - **Cambio de contraseña**: autoservicio (`PUT /api/usuarios/me/password`, exige la contraseña
    **actual** y que la **nueva sea distinta**) **y** reseteo por ADMIN (`PUT /api/usuarios/{id}/password`,
    sin pedir la actual).
  - **Bloqueo de cuentas** (columna `activo`): **manual** por ADMIN (`PUT /{id}/bloquear` y
    `/desbloquear`) **y automático** tras **5 fallos consecutivos** por usuario. Una cuenta con
    `activo=false` no puede autenticarse → **403**; el desbloqueo lo hace un ADMIN. Un JWT ya emitido
    deja de valer al bloquear (se comprueba `isEnabled()`).
  - **Rate limiting del login**: por **usuario + IP**, **5 fallos / 15 min** → **429** (`Retry-After`).
    Solo cuentan los intentos **fallidos**; un login correcto reinicia los contadores. Almacén **en
    memoria** (apto para este monolito de una instancia). Parámetros en `app.seguridad.login`.
  - Gestión de usuarios (listar/resetear/bloquear/desbloquear) es **solo ADMIN**; el cambio de la
    propia contraseña, cualquier usuario autenticado.
- **Observabilidad y operación** (Task 14):
  - **Actuator**: `/actuator/health` e `/info` **públicos** (para balanceador/monitoreo); `metrics`,
    `prometheus` y el resto, **solo ADMIN**. `health` revela el detalle por componentes solo a un
    ADMIN autenticado (`show-details: when-authorized`).
  - **Métricas en Prometheus**: se expone `/actuator/prometheus` (Micrometer) como formato estándar
    para scrapeo. *(Consecuencia de ponerlo tras ADMIN: un Prometheus externo debe scrapear con
    credenciales; si molestara, la alternativa es el puerto de management separado.)*
  - **Logs**: JSON estructurado **solo en el perfil `prod`**; en dev/local se mantienen legibles.
    Cada petición lleva un `requestId` (correlación) propagado por MDC y cabecera `X-Request-Id`.
  - **Docker**: imagen propia (Dockerfile multi-stage, no-root, *layered jars*) y `docker compose up`
    levanta **app + BD** juntas (la app usa el perfil `prod`).

## Modelo de datos (detalle)
### usuarios
| Columna | Tipo | Notas |
|---|---|---|
| id | BIGSERIAL | PK |
| username | VARCHAR | UNIQUE, NOT NULL |
| password | VARCHAR | NOT NULL (hash BCrypt) |
| rol | VARCHAR | NOT NULL, DEFAULT 'USER'. Mapeado a enum `RolUsuario` (`ADMIN`/`USER`) con `@Enumerated(STRING)` |
| activo | BOOLEAN | NOT NULL, DEFAULT true (Task 13, `V4__usuarios_activo.sql`). `false` = cuenta bloqueada |
| created_at | TIMESTAMPTZ | DEFAULT now() |

### refresh_tokens (Task 8, migración `V3__refresh_token.sql`)
| Columna | Tipo | Notas |
|---|---|---|
| id | BIGINT IDENTITY | PK |
| token | VARCHAR(255) | UNIQUE, NOT NULL (UUID opaco) |
| usuario_id | BIGINT | FK → usuarios(id), NOT NULL, `ON DELETE CASCADE` |
| expira_en | TIMESTAMPTZ | NOT NULL |
| revocado | BOOLEAN | NOT NULL, DEFAULT false |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

Índice `idx_refresh_tokens_usuario` por `(usuario_id)`.

### salas
| Columna | Tipo | Notas |
|---|---|---|
| id | BIGSERIAL | PK |
| nombre | VARCHAR | UNIQUE, NOT NULL |
| ubicacion | VARCHAR | NULL |
| capacidad | INT | NULL, CHECK (capacidad > 0) |
| activa | BOOLEAN | NOT NULL, DEFAULT true |
| created_at | TIMESTAMPTZ | DEFAULT now() |

### reservas
| Columna | Tipo | Notas |
|---|---|---|
| id | BIGSERIAL | PK |
| sala_id | BIGINT | FK → salas(id), NOT NULL |
| responsable | VARCHAR | NOT NULL |
| inicio | TIMESTAMPTZ | NOT NULL |
| fin | TIMESTAMPTZ | NOT NULL |
| estado | VARCHAR | NOT NULL, DEFAULT 'ACTIVA' |
| created_at | TIMESTAMPTZ | DEFAULT now() |

Constraints de `reservas`:
- `CHECK (fin > inicio)`.
- *Exclusion constraint* (requiere extensión `btree_gist`):
  `EXCLUDE USING gist (sala_id WITH =, tstzrange(inicio, fin) WITH &&) WHERE (estado = 'ACTIVA')`.
- Índice por `(sala_id, inicio, fin)` para consultas/filtros.

## Patrones de diseño previstos
Repository, DTO + Mapper, Specification (filtros dinámicos de reservas), Global Exception
Handler (ProblemDetail RFC-7807), Builder, Dependency Injection, Filter Chain (JWT).

## Aprendizajes / notas técnicas
- **Versiones**: Spring Boot 3.3.5, springdoc-openapi 2.6.0, Lombok. Java compilado con
  `maven.compiler.release=17` sobre JDK 21.
- **Puerto Postgres (host)**: **5439** (no 5432/5437, ya ocupados por otras instancias Docker
  del equipo: `labgarcias_db_app` usa 5437). Contenedor `sala-reserva-db` atado a `127.0.0.1`.
- **Config datasource** por variables de entorno con defaults locales (`DB_URL`, `DB_USER`,
  `DB_PASSWORD`, `SERVER_PORT`) en `application.yml`.
- **Flyway** gobierna el esquema (`spring.jpa.hibernate.ddl-auto=validate`). Las migraciones
  viven en `src/main/resources/db/migration` (se crean en Task 2).
- **Orden de dependencias**: seguridad/JWT se añaden en Task 3 (no antes, para que Swagger sea
  accesible durante el bootstrap); Testcontainers en Task 6.
- **Swagger UI**: `http://localhost:8080/swagger-ui.html`; OpenAPI JSON en `/v3/api-docs`.
- **Migraciones Flyway** (Task 2): `V1__init.sql` (esquema + `btree_gist` + exclusion constraint
  `excl_reservas_solape`) y `V2__seed.sql`. IDs con `GENERATED BY DEFAULT AS IDENTITY`.
  El rango `tstzrange(inicio, fin)` usa `[)`: reservas contiguas (fin == inicio) NO solapan.
- **Usuario semilla**: `admin` / `admin123` (rol `ADMIN`). Hash BCrypt `$2a$10$` almacenado en
  `V2__seed.sql`. Útil para login/README. En V2 **no** se siembran salas (para no acoplar los
  tests); las salas de demo se crean vía API.
- **Seguridad JWT** (Task 3): jjwt 0.12.6 (API nueva `Jwts.builder().signWith(key)` y
  `Jwts.parser().verifyWith(key)`). Secreto en `app.jwt.secret` (env `JWT_SECRET`), expiración
  `app.jwt.expiration-ms` (default **15 min** desde Task 8; antes 1h). Token firma HS384/HS256 según tamaño de clave.
  `register` crea usuarios con rol `USER`; login usa `AuthenticationManager` + `UsuarioDetailsService`.
- **Rutas públicas**: `/api/auth/**`, Swagger/OpenAPI, GET de `/api/salas/**` y `/api/reservas/**`,
  y **`/error`**. `/error` es necesario en la lista: ante un 404, Spring reenvía a `/error` y
  `OncePerRequestFilter` no corre en el *error dispatch* (`shouldNotFilterErrorDispatch`), por lo
  que sin permitir `/error` un 404 público se convertiría en 401.
- **Errores**: `GlobalExceptionHandler` (`@RestControllerAdvice`) devuelve `ProblemDetail`
  (400 validación con mapa `errores`, 409 duplicado, 401 credenciales). 401/403 de la capa de
  seguridad (filtros) se emiten como JSON desde `SecurityConfig` (entryPoint/accessDeniedHandler).
- **Módulo salas** (Task 4): `POST /api/salas` (JWT) crea sala activa; nombre único
  (case-insensitive) → 409 `SalaYaExisteException`. `GET /api/salas` (público) lista ordenado por
  nombre. DTOs `CrearSalaRequest` (solo `nombre` obligatorio; `capacidad` `@Positive`) y
  `SalaResponse`. Mapeo vía métodos estáticos `from(...)` en los records (sin librería de mapper).
- **Módulo reservas** (Task 5): `Reserva` con `@ManyToOne Sala` y `estado` enum
  (`@Enumerated(STRING)`). `POST /api/reservas` (JWT): 404 sala inexistente, 400 fin<=inicio,
  409 solape (chequeo en servicio con `existeSolape` + red de seguridad por
  `DataIntegrityViolationException` de la exclusion constraint). `DELETE /api/reservas/{id}` (JWT)
  = borrado lógico idempotente (estado→CANCELADA; libera el horario). `GET /api/reservas`
  (público) con filtros `salaId` y `fecha` (fecha interpretada en UTC, intersección de día) vía
  **JPA Specifications** (`ReservaSpecifications`, métodos null-safe) y paginación
  (`@PageableDefault size=20, sort=inicio ASC`). Respuesta envuelta en `PaginaResponse<T>`
  (no se expone `Page` interno). Fechas como `OffsetDateTime` ISO-8601.
- **Tests** (Task 6): unitarios con Mockito (`ReservaServiceTest`, `JwtServiceTest`) e
  integración `ReservaIntegrationTest` (`@SpringBootTest` + `@AutoConfigureMockMvc` +
  Testcontainers `PostgreSQLContainer` con `@ServiceConnection`, que corre las migraciones
  reales). Login como `admin` semilla para obtener el token dentro del test. 14 tests en Task 6
  (17 en total tras Task 8).
- **IMPORTANTE — compatibilidad Docker 29 + Testcontainers**: docker-java (gestionado por Spring
  Boot 3.3.5) hace el *ping* con API **1.32**, que Docker Engine 29 rechaza (mínimo **1.44**).
  Solución aplicada: propiedad de sistema `api.version=1.44` inyectada al JVM de tests vía
  `maven-surefire-plugin` (`<systemPropertyVariables>`), controlada por la propiedad
  `docker.api.version` del `pom.xml`. Sin esto, los tests de integración fallan con
  "client version 1.32 is too old". Subir solo `testcontainers.version` NO basta (docker-java lo
  fija Spring Boot). Los tests requieren Docker corriendo.
- **Documentación** (Task 7): `README.md` con ejecución, variables de entorno, endpoints,
  ejemplos `curl`, modelo de datos, tests y las secciones para el evaluador (decisiones, qué haría
  con más tiempo, uso de IA).
- **Roles + refresh tokens** (Task 8): autorización por roles con enum `RolUsuario` y
  `@Enumerated(STRING)`; en `SecurityConfig`, `.requestMatchers(HttpMethod.POST, "/api/salas")
  .hasRole("ADMIN")` **antes** de `anyRequest().authenticated()` (el orden importa). Clave:
  `hasRole("ADMIN")` añade solo el prefijo `ROLE_`, que casa con la autoridad `ROLE_ADMIN` que ya
  genera `UsuarioDetailsService` (no usar `ROLE_ADMIN` en `hasRole`, sería doble prefijo). El 403
  lo emite el `accessDeniedHandler` de `SecurityConfig`. Refresh token **opaco/persistido** (no
  JWT) para poder **revocarlo**; `RefreshToken.usuario` es `@ManyToOne(LAZY)` con `@JoinColumn`
  (no `@Column`), y `validar(...)` es `@Transactional(readOnly=true)` + `RefreshTokenResponse`
  expone `username` (String), nunca la entidad `Usuario` (evita `LazyInitializationException` y no
  filtra el hash). `expira_en` como `OffsetDateTime` (coherente con `TIMESTAMPTZ`). `JwtProperties`
  gana `refreshExpirationMs` (`app.jwt.refresh-expiration-ms`); access a 15 min, refresh a 7 días.
  Test: `AuthMejorasIntegrationTest`. **Gotcha de tests**: `import org.junit.jupiter.api.Test`
  (NO `org.junit.Test` de JUnit 4 — compila por classpath transitivo pero el motor Jupiter no lo
  ejecuta → `Tests run: 0` en silencio); el header `Authorization` necesita `"Bearer "` **con
  espacio**; no asseres desigualdad del token refrescado (el `issuedAt` es por segundos, puede
  salir idéntico).
- **Reglas de negocio** (Task 9): validaciones en `ReservaService.validarReglas(sala, request)`,
  invocado al inicio de `crear(...)` antes del chequeo de solape. Orden: sala activa → `fin>inicio`
  → no-pasado → duración máx. → mismo día → ventana horaria. Límites externalizados en
  `ReglasReservaProperties` (record `@ConfigurationProperties("app.reservas")`:
  `LocalTime horaApertura`, `LocalTime horaCierre`, `Duration duracionMaxima`), habilitado en
  `SecurityConfig` junto a `JwtProperties` (`@EnableConfigurationProperties({...})`). La ventana se
  compara con `inicio.toLocalTime()`/`fin.toLocalTime()` (hora local del offset) y el mismo-día con
  `toLocalDate()`. **Gotcha de tests**: las fechas fijas `2026-12-01` quedaron en el pasado (hoy
  2026-12-13) y rompían la regla de "no-pasado"; se migraron a **fechas dinámicas a futuro**
  (`OffsetDateTime.now().plusDays(7).withHour(10)...` en el unitario; `LocalDate.now().plusDays(7)`
  en el de integración). `ReservaServiceTest` ya **no** usa `@InjectMocks`: construye el servicio en
  `@BeforeEach` con un `ReglasReservaProperties` real (09:00/18:00/PT4H) porque un record no se
  autoinyecta bien como mock.
- **Zona horaria del filtro** (Task 10): `ReservaSpecifications.enFecha(LocalDate, ZoneId)` calcula
  el día con `fecha.atStartOfDay(zona)` y el fin con `+1 día` sobre el `ZonedDateTime` (DST-correcto,
  días de 23/25 h). `ReservaService.listar(..., String zona, ...)` resuelve la zona (`ZoneId.of`,
  `DateTimeException` → `ReglaNegocioException`/400) o cae a `reglas.zona()`. **Gotcha**:
  `@ConfigurationProperties` **no** convierte `ZoneId` desde String automáticamente → el record
  guarda `String zonaHoraria` y expone `ZoneId zona()` que hace `ZoneId.of(...)`. Test de
  integración observable: una reserva 17:00–18:00 **Z** (válida en horario del offset enviado) cae
  en el día siguiente en `Asia/Tokyo` (+9) → se usa esa diferencia de día para verificar el filtro
  sin chocar con la regla de horario (09:00–18:00) que impide reservas cerca de medianoche.
- **Cobertura de pruebas** (Task 11): tres tipos de test. **`@WebMvcTest`** (capa web aislada):
  `@WebMvcTest(XController.class)` + `@AutoConfigureMockMvc(addFilters=false)` + servicio `@MockBean`;
  **gotcha**: el slice web también instancia `JwtAuthenticationFilter` (es un bean de tipo `Filter`),
  así que hay que declarar `@MockBean JwtService` y `@MockBean UsuarioDetailsService` para que el
  contexto cargue (los filtros no corren por `addFilters=false`). `GlobalExceptionHandler`
  (`@RestControllerAdvice`) sí lo carga el slice, por eso se puede probar el mapeo de excepciones a
  HTTP con el servicio lanzando la excepción. **Concurrencia**: `@SpringBootTest` + Testcontainers;
  N hilos con `CountDownLatch` (arranque simultáneo) llaman a `reservaService.crear(...)` con el
  mismo horario; la *exclusion constraint* garantiza 1 éxito y N-1 `SolapeReservaException` (el
  servicio traduce la `DataIntegrityViolationException` del flush). **Casos borde** útiles: duración
  == máximo (válida), fin == hora de cierre (válido), cruce de medianoche (→400).
- **Filtros y orden del listado** (Task 12): `GET /api/reservas` filtra además por `responsable`
  (contiene, case-insensitive), `estado` (`ACTIVA`/`CANCELADA`) y rango `desde`/`hasta` (fechas en
  la `zona`, inclusive, intersección). Specifications añadidas: `deResponsable` (ILIKE con
  `cb.lower` + `%..%`), `conEstado` (equal), `enRango` (cada extremo opcional; `hasta` + 1 día
  DST-correcto). Criterios agrupados en el record `ReservaFiltro`; firma
  `ReservaService.listar(ReservaFiltro, Pageable)`. `estado` se recibe como `String` y se convierte
  (`EstadoReserva.valueOf`, inválido → `ReglaNegocioException`/400). **Orden con lista blanca**:
  `validarOrden(Pageable)` recorre `pageable.getSort()` y exige que cada propiedad esté en
  `{id, inicio, fin, responsable, estado}` (si no, 400; evita 500 por `PropertyReferenceException`
  y no expone campos internos como el hash). **Gotcha de tests**: al cambiar la firma de `listar`
  hubo que actualizar los stubs de `@WebMvcTest` (`listar(any(), any())`) y del unitario.
- **Gestión de usuarios + rate limiting** (Task 13): estado del login en memoria en `ControlAccesoLogin`
  (`@Component`, dos `ConcurrentHashMap`: ventana fija por `usuario|ip` para el 429, y fallos
  consecutivos por usuario para el bloqueo). Parámetros en `SeguridadLoginProperties`
  (`app.seguridad.login`), habilitado en `SecurityConfig` (`@EnableConfigurationProperties`).
  `AuthService.login(request, ip)` orquesta: `verificarLimite` (429) → cuenta bloqueada (403) →
  `authenticate` → en fallo `registrarFallo` y, si llega a `maxIntentos`, `activo=false` + 403; en
  éxito `exito(...)` reinicia contadores. **GOTCHA crítico**: `login` **no** debe ser `@Transactional`
  — el `save(activo=false)` del bloqueo automático termina lanzando `CuentaBloqueadaException`
  (RuntimeException) y un rollback por defecto **descartaría el bloqueo**; sin `@Transactional`, el
  `save` de Spring Data confirma en su propia transacción. La IP llega del controller
  (`HttpServletRequest.getRemoteAddr()`). Revocación de JWT de cuentas bloqueadas:
  `UsuarioDetailsService` pone `.disabled(!activo)` **y** `JwtAuthenticationFilter` exige
  `userDetails.isEnabled()` antes de autenticar (el filtro no pasa por el `AuthenticationProvider`,
  que es quien normalmente valida `enabled`). Excepciones nuevas: `CuentaBloqueadaException` (403),
  `DemasiadosIntentosException` (429, lleva `retryAfterSegundos` y setea cabecera `Retry-After` vía
  `ResponseEntity<ProblemDetail>`). **Gotcha de tests de integración**: el estado en memoria es un
  singleton compartido entre tests del mismo contexto → `GestionUsuariosIntegrationTest` llama a
  `controlAcceso.reiniciarTodo()` en `@BeforeEach`; el test de rate limiting usa un **usuario
  inexistente** (`fantasma`) para aislar el 429 del bloqueo de cuenta (que solo aplica a usuarios
  existentes). `PUT /me/password` requiere `authenticated()` **antes** de la regla `/api/usuarios/**
  → ADMIN` en `SecurityConfig` (el orden importa).
- **Observabilidad y operación** (Task 14): `spring-boot-starter-actuator` + `micrometer-registry-prometheus`.
  **Gotchas de versión (Spring Boot 3.3.5, no 3.4)**: (1) el *structured logging* nativo es de 3.4 →
  aquí se usa `logstash-logback-encoder` (v8.0, que casa con logback 1.5 de Boot 3.3) en un
  `logback-spring.xml` con bloques `<springProfile name="prod">` para JSON y `name="!prod">` para
  consola; (2) la propiedad `management.endpoint.<id>.access` también es de 3.4 → en 3.3 basta con la
  exposición (`management.endpoints.web.exposure.include`) y `enabled`. `build-info` se añade como
  `execution` del `spring-boot-maven-plugin` (genera `META-INF/build-info.properties` → puebla
  `/actuator/info`). Seguridad: en `SecurityConfig`, `/actuator/health/**` e `/actuator/info`
  `permitAll` **antes** de `/actuator/** hasRole("ADMIN")` (el orden importa). `RequestIdFilter`
  (`OncePerRequestFilter`, `@Order(HIGHEST_PRECEDENCE)`) setea el MDC `requestId` y **lo limpia en
  `finally`** (el hilo se reutiliza). **Docker**: Dockerfile multi-stage; el `ENTRYPOINT` usa
  `org.springframework.boot.loader.launch.JarLauncher` (nuevo paquete `.launch` desde Boot 3.2). El
  `layertools` jarmode sale **deprecado** en 3.3 (funciona; alternativa nueva `-Djarmode=tools extract
  --layers --launcher`). En compose, la app conecta a `db:5432` (red interna), no al `5439` del host.
- **Concurrencia de reservas: deadlock → 409** (Task 15, resuelve la fragilidad detectada en Task 11).
  Bajo carga, los perdedores de la carrera pueden fallar con **`deadlock detected` (`40P01` →
  `CannotAcquireLockException`)** en vez de con la violación de la *exclusion constraint* (`23P01` →
  `DataIntegrityViolationException` → `SolapeReservaException`). El interbloqueo nace de la contención
  entre inserciones sobre el mismo rango del índice GiST de `excl_reservas_solape`. **Arreglo**:
  `ReservaService.crear` captura ahora **ambas** excepciones y las traduce a `SolapeReservaException`/409
  (antes el deadlock salía como 500). Es correcto porque en este flujo de inserción el único punto de
  contención es ese índice, así que un interbloqueo aquí implica igualmente solape. El
  `ReservaConcurrenciaIntegrationTest` (que solo tolera `SolapeReservaException`) deja de ser *flaky*:
  pasa de forma estable aunque el log registre deadlocks. Alternativa más "pura" descartada por
  complejidad: reintentar la transacción en deadlock (requiere el reintento fuera de `@Transactional`).
- **Frontend `sala-front/`** (Task 16, Etapa A). SPA independiente en **React 19 + TypeScript (Vite 8)**,
  **Tailwind CSS v4** (`@tailwindcss/vite`, tema sobrio: neutros stone + acento teal como `--color-brand-*`),
  **Redux Toolkit** (estado de sesión: `authSlice`, persistido en `localStorage` bajo `sala.auth`),
  **TanStack Query** (estado de servidor) y **React Router** (guardas `ProtectedRoute` + `RoleRoute`).
  Cliente HTTP `src/api/client.ts`: axios con *interceptor* que adjunta `Authorization: Bearer` y, ante
  **401**, refresca el token una sola vez (single-flight) y reintenta; si falla, cierra sesión. En dev,
  **proxy de Vite** (`/api → http://localhost:8080`) evita CORS (el backend no lo configura). Entrega por
  etapas: A (auth+routing, hecha), **B (salas: carrusel USER + reservar / tabla ADMIN + crear, hecha)**,
  C (reservas ADMIN), D (usuarios ADMIN). Capa de datos con TanStack Query por feature
  (`features/<x>/queries.ts`, p. ej. `useSalas`, `useCrearSala`, `useCrearReserva`; las mutaciones
  invalidan su `queryKey`). Verificación del front: `npm run build` (tsc+vite) y `npm run lint` (oxlint).
- **Convención de fechas del front** (`src/lib/fecha.ts`): al crear reservas se envía un `OffsetDateTime`
  ISO con el **offset local del navegador** (`aOffsetIso(fecha, hora)` → p. ej. `...T10:00:00-03:00`),
  porque el backend evalúa el horario permitido (09:00–18:00, máx. 4 h) sobre la **hora local del offset
  enviado**. El modal de reserva ofrece slots de 30 min dentro de esa franja y valida fin>inicio y ≤4 h en
  cliente, pero el backend sigue siendo la fuente de verdad (409 solape / 400 regla de negocio).
- **IMPORTANTE — el rol ahora viaja al cliente** (cambio de backend hecho en Task 16 para habilitar el
  front). Antes, el JWT solo llevaba el `username` (subject) y `AuthResponse` no exponía el rol, así que
  el cliente no podía saber si era ADMIN o USER. Ahora: `AuthResponse` incluye `username` y `rol`, y el
  JWT lleva un claim `rol` (`JwtService.generarToken(username, rol)` + `extraerRol`). **La autorización
  del servidor NO cambió**: sigue basándose en las *authorities* de `UserDetails`; el claim es solo
  informativo para el cliente. `JwtService.generarToken(username)` se mantuvo como overload para no
  romper `JwtServiceTest`.
- **Estado del proyecto**: completadas las 7 tareas base + Task 8 (roles + refresh tokens) + Task 9
  (reglas de negocio) + Task 10 (zona del filtro) + Task 11 (cobertura de pruebas) + Task 12
  (filtros y orden) + Task 13 (gestión de usuarios + rate limiting) + Task 14 (observabilidad y
  operación) + Task 15 (fix deadlock de concurrencia → 409). **Backend: 73 tests en verde.** En curso:
  Task 16 (frontend `sala-front`, Etapa A). Flujo de trabajo: rama por tarea (`feature/task-<n>`), reporte +
  confirmación por tarea, **commit y push por el usuario**.
