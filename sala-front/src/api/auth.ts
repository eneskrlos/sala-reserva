import { api } from './client'
import type { AuthResponse, LoginRequest, RegisterRequest, Usuario } from './types'

/** POST /api/auth/login */
export async function login(body: LoginRequest): Promise<AuthResponse> {
  const { data } = await api.post<AuthResponse>('/api/auth/login', body)
  return data
}

/** POST /api/auth/register (crea siempre rol USER; devuelve el usuario, no un token). */
export async function register(body: RegisterRequest): Promise<Usuario> {
  const { data } = await api.post<Usuario>('/api/auth/register', body)
  return data
}
