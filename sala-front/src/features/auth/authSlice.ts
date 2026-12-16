import { createSlice, type PayloadAction } from '@reduxjs/toolkit'
import type { AuthResponse, Rol } from '../../api/types'
import { borrarSesion, guardarSesion, leerSesion } from './authStorage'

export interface AuthState {
  token: string | null
  refreshToken: string | null
  username: string | null
  rol: Rol | null
}

function estadoInicial(): AuthState {
  const sesion = leerSesion()
  return {
    token: sesion?.token ?? null,
    refreshToken: sesion?.refreshToken ?? null,
    username: sesion?.username ?? null,
    rol: sesion?.rol ?? null,
  }
}

const authSlice = createSlice({
  name: 'auth',
  initialState: estadoInicial(),
  reducers: {
    /** Guarda la sesión tras un login/registro correcto y la persiste. */
    sesionIniciada(state, action: PayloadAction<AuthResponse>) {
      const { token, refreshToken, username, rol } = action.payload
      state.token = token
      state.refreshToken = refreshToken
      state.username = username
      state.rol = rol
      guardarSesion({ token, refreshToken, username, rol })
    },
    /** Actualiza solo el access token tras un refresh. */
    tokenRefrescado(state, action: PayloadAction<AuthResponse>) {
      const { token, refreshToken, username, rol } = action.payload
      state.token = token
      state.refreshToken = refreshToken
      guardarSesion({ token, refreshToken, username, rol })
    },
    /** Cierra la sesión y limpia el almacenamiento. */
    sesionCerrada(state) {
      state.token = null
      state.refreshToken = null
      state.username = null
      state.rol = null
      borrarSesion()
    },
  },
})

export const { sesionIniciada, tokenRefrescado, sesionCerrada } = authSlice.actions
export default authSlice.reducer
