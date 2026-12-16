import { AxiosError } from 'axios'
import type { ApiError } from './types'

/** Extrae un mensaje legible de un error de axios/el backend. */
export function mensajeDeError(error: unknown, porDefecto = 'Ocurrió un error inesperado.'): string {
  if (error instanceof AxiosError) {
    const data = error.response?.data as ApiError | undefined
    if (data?.errores) {
      const primero = Object.values(data.errores)[0]
      if (primero) return primero
    }
    if (data?.detail) return data.detail
    if (data?.title) return data.title
    if (error.code === 'ERR_NETWORK') {
      return 'No se pudo conectar con el servidor. ¿Está el backend en marcha?'
    }
  }
  return porDefecto
}
