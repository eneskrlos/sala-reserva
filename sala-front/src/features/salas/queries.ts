import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { crearSala, getSalas } from '../../api/salas'
import type { CrearSalaRequest } from '../../api/types'

export const salasKeys = {
  all: ['salas'] as const,
}

/** Lista de salas (pública). */
export function useSalas() {
  return useQuery({
    queryKey: salasKeys.all,
    queryFn: getSalas,
  })
}

/** Crear sala (ADMIN). Invalida la lista al terminar. */
export function useCrearSala() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (body: CrearSalaRequest) => crearSala(body),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: salasKeys.all })
    },
  })
}
