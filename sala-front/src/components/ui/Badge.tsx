import type { ReactNode } from 'react'

type Tono = 'verde' | 'gris' | 'rojo'

const estilos: Record<Tono, string> = {
  verde: 'bg-brand-50 text-brand-800',
  gris: 'bg-stone-100 text-stone-600',
  rojo: 'bg-red-50 text-red-700',
}

export default function Badge({ tono = 'gris', children }: { tono?: Tono; children: ReactNode }) {
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${estilos[tono]}`}>
      {children}
    </span>
  )
}
