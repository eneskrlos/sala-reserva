import type { ReactNode } from 'react'

/** Tarjeta de "en construcción" para las vistas que llegan en etapas posteriores. */
export default function Placeholder({
  titulo,
  descripcion,
  etapa,
  children,
}: {
  titulo: string
  descripcion: string
  etapa: string
  children?: ReactNode
}) {
  return (
    <section className="rounded-2xl border border-stone-200 bg-white p-8 shadow-sm">
      <span className="inline-block rounded-full bg-brand-50 px-3 py-1 text-xs font-semibold text-brand-800">
        {etapa}
      </span>
      <h2 className="mt-3 text-xl font-semibold text-ink">{titulo}</h2>
      <p className="mt-2 max-w-2xl text-sm text-muted">{descripcion}</p>
      {children && <div className="mt-6">{children}</div>}
    </section>
  )
}
