import Placeholder from '../components/ui/Placeholder'
import { useAuth } from '../features/auth/useAuth'

export default function SalasPage() {
  const { username, isAdmin } = useAuth()

  return (
    <div className="flex flex-col gap-6">
      <div>
        <h1 className="text-2xl font-semibold text-ink">
          Hola, {username} 👋
        </h1>
        <p className="mt-1 text-sm text-muted">
          {isAdmin
            ? 'Vista de administración de salas.'
            : 'Explora las salas disponibles y reserva la que necesites.'}
        </p>
      </div>

      <Placeholder
        etapa="Etapa B — próxima entrega"
        titulo="Listado de salas"
        descripcion={
          isAdmin
            ? 'Aquí verás las salas en formato tabla, con acciones de administración (crear sala, ver estado).'
            : 'Aquí verás las salas como un carrusel estilo airbnb, con su capacidad y ubicación, y podrás abrir cada una para reservarla.'
        }
      >
        <p className="text-xs text-muted">
          La sesión y el enrutado por rol ya funcionan: estás viendo la variante{' '}
          <strong>{isAdmin ? 'ADMIN (tabla)' : 'USER (carrusel)'}</strong>.
        </p>
      </Placeholder>
    </div>
  )
}
