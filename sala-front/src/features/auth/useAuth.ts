import { useAppDispatch, useAppSelector } from '../../app/hooks'
import type { AuthResponse } from '../../api/types'
import { sesionCerrada, sesionIniciada } from './authSlice'

/** Acceso cómodo y tipado al estado de sesión y sus acciones. */
export function useAuth() {
  const dispatch = useAppDispatch()
  const { token, username, rol } = useAppSelector((s) => s.auth)

  return {
    token,
    username,
    rol,
    isAuthenticated: !!token,
    isAdmin: rol === 'ADMIN',
    iniciarSesion: (resp: AuthResponse) => dispatch(sesionIniciada(resp)),
    cerrarSesion: () => dispatch(sesionCerrada()),
  }
}
