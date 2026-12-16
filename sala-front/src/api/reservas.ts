import { api } from './client'
import type { CrearReservaRequest, Pagina, Reserva } from './types'

export interface ReservaFiltro {
  salaId?: number
  fecha?: string
  desde?: string
  hasta?: string
  responsable?: string
  estado?: string
  zona?: string
  page?: number
  size?: number
  sort?: string
}

/** GET /api/reservas (público): listado paginado con filtros. */
export async function getReservas(filtro: ReservaFiltro = {}): Promise<Pagina<Reserva>> {
  const { data } = await api.get<Pagina<Reserva>>('/api/reservas', { params: filtro })
  return data
}

/** POST /api/reservas (requiere JWT): crea una reserva. 409 si la sala está ocupada. */
export async function crearReserva(body: CrearReservaRequest): Promise<Reserva> {
  const { data } = await api.post<Reserva>('/api/reservas', body)
  return data
}

/** DELETE /api/reservas/{id} (requiere JWT): cancela (borrado lógico). */
export async function cancelarReserva(id: number): Promise<void> {
  await api.delete(`/api/reservas/${id}`)
}
