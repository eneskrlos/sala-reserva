import { useState } from 'react'
import { mensajeDeError } from '../api/errors'
import type { Sala } from '../api/types'
import Alert from '../components/ui/Alert'
import Button from '../components/ui/Button'
import Spinner from '../components/ui/Spinner'
import { useAuth } from '../features/auth/useAuth'
import CrearSalaModal from '../features/salas/components/CrearSalaModal'
import ReservaModal from '../features/salas/components/ReservaModal'
import SalasCarousel from '../features/salas/components/SalasCarousel'
import SalasTable from '../features/salas/components/SalasTable'
import { useSalas } from '../features/salas/queries'

export default function SalasPage() {
  const { username, isAdmin } = useAuth()
  const { data: salas, isLoading, isError, error } = useSalas()

  // USER: sala a reservar. ADMIN: modal de creación.
  const [salaAReservar, setSalaAReservar] = useState<Sala | null>(null)
  const [crearAbierto, setCrearAbierto] = useState(false)

  return (
    <div className="flex flex-col gap-6">
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold text-ink">
            {isAdmin ? 'Salas' : `Hola, ${username} 👋`}
          </h1>
          <p className="mt-1 text-sm text-muted">
            {isAdmin
              ? 'Administra las salas de reuniones.'
              : 'Explora las salas disponibles y reserva la que necesites.'}
          </p>
        </div>
        {isAdmin && <Button onClick={() => setCrearAbierto(true)}>+ Nueva sala</Button>}
      </div>

      {isLoading && <Spinner label="Cargando salas…" />}

      {isError && <Alert tipo="error">{mensajeDeError(error, 'No se pudieron cargar las salas.')}</Alert>}

      {salas && salas.length === 0 && (
        <div className="rounded-2xl border border-dashed border-stone-300 bg-white p-10 text-center">
          <p className="text-sm text-muted">
            Todavía no hay salas{isAdmin ? '. Crea la primera con "Nueva sala".' : ' disponibles.'}
          </p>
        </div>
      )}

      {salas && salas.length > 0 && (
        isAdmin ? (
          <SalasTable salas={salas} />
        ) : (
          <SalasCarousel salas={salas} onReservar={setSalaAReservar} />
        )
      )}

      {/* Modales */}
      {!isAdmin && salaAReservar && (
        <ReservaModal sala={salaAReservar} onCerrar={() => setSalaAReservar(null)} />
      )}
      {isAdmin && <CrearSalaModal abierto={crearAbierto} onCerrar={() => setCrearAbierto(false)} />}
    </div>
  )
}
