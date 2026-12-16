import { NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../../features/auth/useAuth'
import Button from '../ui/Button'

/** Enlaces de navegación visibles según el rol. */
function enlaces(isAdmin: boolean) {
  const base = [{ to: '/salas', label: 'Salas' }]
  if (isAdmin) {
    base.push({ to: '/reservas', label: 'Reservas' }, { to: '/usuarios', label: 'Usuarios' })
  }
  return base
}

export default function Navbar() {
  const { username, rol, isAdmin, cerrarSesion } = useAuth()
  const navigate = useNavigate()

  const salir = () => {
    cerrarSesion()
    navigate('/login', { replace: true })
  }

  return (
    <header className="sticky top-0 z-10 border-b border-stone-200 bg-white/90 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-4 sm:px-6">
        <div className="flex items-center gap-8">
          <NavLink to="/salas" className="flex items-center gap-2 font-semibold text-ink">
            <span className="grid h-8 w-8 place-items-center rounded-lg bg-brand-700 text-sm font-bold text-white">
              SR
            </span>
            <span className="hidden sm:inline">Salas &amp; Reuniones</span>
          </NavLink>
          <nav className="flex items-center gap-1">
            {enlaces(isAdmin).map((e) => (
              <NavLink
                key={e.to}
                to={e.to}
                className={({ isActive }) =>
                  `rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
                    isActive ? 'bg-brand-50 text-brand-800' : 'text-muted hover:bg-stone-100'
                  }`
                }
              >
                {e.label}
              </NavLink>
            ))}
          </nav>
        </div>

        <div className="flex items-center gap-3">
          <div className="hidden text-right sm:block">
            <p className="text-sm font-medium text-ink">{username}</p>
            <p className="text-xs text-muted">{rol === 'ADMIN' ? 'Administrador' : 'Usuario'}</p>
          </div>
          <Button variante="secondary" onClick={salir} className="px-3 py-2">
            Salir
          </Button>
        </div>
      </div>
    </header>
  )
}
