// Tipos espejo de los DTOs del backend (com.reuniones.salareserva.*).
// Mantener alineados con los records de Java.

export type Rol = 'ADMIN' | 'USER'

/** Respuesta de /api/auth/login y /api/auth/refresh. */
export interface AuthResponse {
  token: string
  tokenType: string
  expiresInMs: number
  refreshToken: string
  username: string
  rol: Rol
}

export interface LoginRequest {
  username: string
  password: string
}

export interface RegisterRequest {
  username: string
  password: string
}

/** Representación pública de un usuario (UsuarioResponse). */
export interface Usuario {
  id: number
  username: string
  rol: Rol
  activo: boolean
}

/** Sala (SalaResponse). */
export interface Sala {
  id: number
  nombre: string
  ubicacion: string | null
  capacidad: number | null
  activa: boolean
}

export interface CrearSalaRequest {
  nombre: string
  ubicacion?: string | null
  capacidad?: number | null
}

export type EstadoReserva = 'ACTIVA' | 'CANCELADA'

/** Reserva (ReservaResponse). Fechas en ISO-8601 con offset. */
export interface Reserva {
  id: number
  salaId: number
  salaNombre: string
  responsable: string
  inicio: string
  fin: string
  estado: EstadoReserva
}

export interface CrearReservaRequest {
  salaId: number
  responsable: string
  inicio: string
  fin: string
}

/** Envoltorio de respuesta paginada (PaginaResponse<T>). */
export interface Pagina<T> {
  contenido: T[]
  pagina: number
  tamano: number
  totalElementos: number
  totalPaginas: number
  ultima: boolean
}

/** Cuerpo de error del backend (ProblemDetail RFC-7807 o el JSON de seguridad). */
export interface ApiError {
  status?: number
  title?: string
  detail?: string
  errores?: Record<string, string>
  retryAfterSegundos?: number
}
