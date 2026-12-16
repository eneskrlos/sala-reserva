import type { Rol } from '../../api/types'

/** Sesión persistida en localStorage para sobrevivir recargas de página. */
export interface SesionGuardada {
  token: string
  refreshToken: string
  username: string
  rol: Rol
}

const CLAVE = 'sala.auth'

export function leerSesion(): SesionGuardada | null {
  try {
    const crudo = localStorage.getItem(CLAVE)
    if (!crudo) return null
    const dato = JSON.parse(crudo) as SesionGuardada
    if (!dato.token || !dato.rol) return null
    return dato
  } catch {
    return null
  }
}

export function guardarSesion(sesion: SesionGuardada): void {
  localStorage.setItem(CLAVE, JSON.stringify(sesion))
}

export function borrarSesion(): void {
  localStorage.removeItem(CLAVE)
}
