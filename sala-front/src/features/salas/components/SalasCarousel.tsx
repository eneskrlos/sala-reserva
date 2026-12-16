import { useRef } from 'react'
import type { Sala } from '../../../api/types'
import SalaCard from './SalaCard'

interface Props {
  salas: Sala[]
  onReservar: (sala: Sala) => void
}

/** Carrusel horizontal (scroll con snap) con botones de avance/retroceso. */
export default function SalasCarousel({ salas, onReservar }: Props) {
  const ref = useRef<HTMLDivElement>(null)

  const desplazar = (dir: 1 | -1) => {
    ref.current?.scrollBy({ left: dir * 320, behavior: 'smooth' })
  }

  return (
    <div className="relative">
      <div className="mb-3 flex justify-end gap-2">
        <button
          onClick={() => desplazar(-1)}
          aria-label="Anterior"
          className="grid h-9 w-9 place-items-center rounded-full border border-stone-300 bg-white text-ink transition hover:bg-stone-50"
        >
          ‹
        </button>
        <button
          onClick={() => desplazar(1)}
          aria-label="Siguiente"
          className="grid h-9 w-9 place-items-center rounded-full border border-stone-300 bg-white text-ink transition hover:bg-stone-50"
        >
          ›
        </button>
      </div>

      <div
        ref={ref}
        className="flex snap-x snap-mandatory gap-4 overflow-x-auto scroll-smooth pb-2 [scrollbar-width:thin]"
      >
        {salas.map((sala) => (
          <div key={sala.id} className="snap-start">
            <SalaCard sala={sala} onReservar={onReservar} />
          </div>
        ))}
      </div>
    </div>
  )
}
