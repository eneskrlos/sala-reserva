import { useMutation, useQueryClient } from '@tanstack/react-query'
import { crearReserva } from '../../api/reservas'
import type { CrearReservaRequest } from '../../api/types'

export const reservasKeys = {
  all: ['reservas'] as const,
}

/** Crear reserva (requiere sesión). Invalida los listados de reservas. */
export function useCrearReserva() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (body: CrearReservaRequest) => crearReserva(body),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: reservasKeys.all })
    },
  })
}
