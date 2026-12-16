import { api } from './client'
import type { CrearSalaRequest, Sala } from './types'

/** GET /api/salas (público): lista todas las salas ordenadas por nombre. */
export async function getSalas(): Promise<Sala[]> {
  const { data } = await api.get<Sala[]>('/api/salas')
  return data
}

/** POST /api/salas (solo ADMIN): crea una sala. */
export async function crearSala(body: CrearSalaRequest): Promise<Sala> {
  const { data } = await api.post<Sala>('/api/salas', body)
  return data
}
