import { Navigate, Outlet } from 'react-router-dom'
import type { Rol } from '../api/types'
import { useAuth } from '../features/auth/useAuth'

/** Restringe un grupo de rutas a los roles indicados (p. ej. solo ADMIN). */
export default function RoleRoute({ permitidos }: { permitidos: Rol[] }) {
  const { rol } = useAuth()

  if (!rol || !permitidos.includes(rol)) {
    return <Navigate to="/salas" replace />
  }
  return <Outlet />
}
