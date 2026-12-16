import type { Sala } from '../../../api/types'
import Badge from '../../../components/ui/Badge'
import Button from '../../../components/ui/Button'

// Degradados sobrios para dar variedad visual a las tarjetas sin usar imágenes.
const DEGRADADOS = [
  'from-brand-700 to-brand-900',
  'from-slate-700 to-slate-900',
  'from-teal-700 to-emerald-900',
  'from-stone-600 to-stone-800',
]

interface Props {
  sala: Sala
  onReservar: (sala: Sala) => void
}

export default function SalaCard({ sala, onReservar }: Props) {
  const degradado = DEGRADADOS[sala.id % DEGRADADOS.length]

  return (
    <article className="flex w-72 shrink-0 flex-col overflow-hidden rounded-2xl border border-stone-200 bg-white shadow-sm transition hover:shadow-md">
      <div className={`relative h-36 bg-gradient-to-br ${degradado}`}>
        <span className="absolute left-3 top-3">
          <Badge tono={sala.activa ? 'verde' : 'rojo'}>
            {sala.activa ? 'Disponible' : 'No disponible'}
          </Badge>
        </span>
        <svg
          className="absolute bottom-3 right-3 h-8 w-8 text-white/80"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.5"
        >
          <path strokeLinecap="round" strokeLinejoin="round" d="M3 21h18M5 21V7l7-4 7 4v14M9 9h1m4 0h1M9 13h1m4 0h1M9 17h1m4 0h1" />
        </svg>
      </div>

      <div className="flex flex-1 flex-col gap-3 p-4">
        <div>
          <h3 className="font-semibold text-ink">{sala.nombre}</h3>
          <p className="mt-0.5 text-sm text-muted">
            {sala.ubicacion || 'Ubicación sin especificar'}
          </p>
        </div>
        <div className="mt-auto flex items-center justify-between">
          <span className="text-sm text-muted">
            {sala.capacidad ? `${sala.capacidad} personas` : 'Capacidad N/D'}
          </span>
          <Button
            variante="primary"
            disabled={!sala.activa}
            onClick={() => onReservar(sala)}
            className="px-3 py-2"
          >
            Reservar
          </Button>
        </div>
      </div>
    </article>
  )
}
