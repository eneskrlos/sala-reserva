# Salas & Reuniones — Frontend (`sala-front`)

Frontend del sistema de reserva de salas. SPA en **React + TypeScript** sobre **Vite**,
con **Tailwind CSS v4**, **Redux Toolkit** (estado de sesión), **TanStack Query** (estado de
servidor) y **React Router** (enrutado y guardas por rol).

> Estado: **Etapa A** — scaffolding, login/registro y enrutado por rol.
> Las vistas de salas, reservas y usuarios llegan en las etapas B, C y D.

## Requisitos
- Node.js 20+ (probado con Node 24).
- El backend corriendo en `http://localhost:8080` (ver el `README.md` de la raíz).

## Puesta en marcha
```bash
npm install
npm run dev        # http://localhost:5173
```
En desarrollo, Vite **proxea** todas las llamadas a `/api` hacia `http://localhost:8080`,
así que no hace falta configurar CORS en el backend.

## Scripts
| Script | Qué hace |
|--------|----------|
| `npm run dev` | Servidor de desarrollo con HMR |
| `npm run build` | Chequeo de tipos (`tsc -b`) + build de producción |
| `npm run preview` | Sirve el build de producción |
| `npm run lint` | Linter (oxlint) |

## Variables de entorno
Copia `.env.example` a `.env`. En desarrollo `VITE_API_BASE_URL` va **vacío** (se usa el proxy).
En producción, si el front se sirve en otro origen, apúntalo al backend.

## Estructura
```
src/
  api/          Cliente axios (token + refresh automático), tipos de los DTOs, llamadas
  app/          Store de Redux, hooks tipados, QueryClient
  features/
    auth/       Slice de sesión, persistencia en localStorage, hook useAuth
  routes/       Guardas (ProtectedRoute, RoleRoute) y definición de rutas
  components/   UI base (Button, Input, Alert…) y layout (Navbar, AuthShell)
  pages/        Login, Registro, Salas, Reservas (ADMIN), Usuarios (ADMIN)
```

## Autenticación y roles
- El login devuelve `token`, `refreshToken`, `username` y `rol` (`ADMIN` | `USER`).
- La sesión se persiste en `localStorage` y sobrevive recargas.
- Si una petición devuelve **401**, el cliente intenta **refrescar** el token una vez
  (single-flight) y reintenta; si falla, cierra la sesión.
- `USER` ve el listado de salas; `ADMIN` ve además **Reservas** y **Usuarios**.
