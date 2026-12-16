import axios, {
  AxiosError,
  type AxiosRequestConfig,
  type InternalAxiosRequestConfig,
} from 'axios'
import { store } from '../app/store'
import { sesionCerrada, tokenRefrescado } from '../features/auth/authSlice'
import type { AuthResponse } from './types'

const baseURL = import.meta.env.VITE_API_BASE_URL ?? ''

/** Instancia principal: todas las llamadas a la API pasan por aquí. */
export const api = axios.create({ baseURL })

// Axios sin interceptores, solo para refrescar el token (evita recursión).
const plano = axios.create({ baseURL })

/** Adjunta el access token a cada petición si existe. */
api.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = store.getState().auth.token
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`)
  }
  return config
})

// Single-flight: si llegan varios 401 a la vez, solo se dispara un refresh y el
// resto espera a la misma promesa.
let refrescoEnCurso: Promise<string | null> | null = null

function esRutaAuth(url?: string): boolean {
  return !!url && url.includes('/api/auth/')
}

async function refrescarToken(): Promise<string | null> {
  const refreshToken = store.getState().auth.refreshToken
  if (!refreshToken) return null
  try {
    const { data } = await plano.post<AuthResponse>('/api/auth/refresh', {
      refreshToken,
    })
    store.dispatch(tokenRefrescado(data))
    return data.token
  } catch {
    return null
  }
}

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const original = error.config as (AxiosRequestConfig & { _retry?: boolean }) | undefined

    // Solo intentamos refrescar ante un 401 que no venga de los endpoints de auth
    // y que no sea ya un reintento.
    if (
      error.response?.status === 401 &&
      original &&
      !original._retry &&
      !esRutaAuth(original.url)
    ) {
      original._retry = true
      refrescoEnCurso = refrescoEnCurso ?? refrescarToken()
      const nuevoToken = await refrescoEnCurso
      refrescoEnCurso = null

      if (nuevoToken) {
        original.headers = {
          ...original.headers,
          Authorization: `Bearer ${nuevoToken}`,
        }
        return api(original)
      }
      // El refresh falló: cerramos sesión.
      store.dispatch(sesionCerrada())
    }
    return Promise.reject(error)
  },
)
