import type { ReactNode } from 'react'

const ANIO = new Date().getFullYear()

/** Marco de dos columnas para login/registro: panel de marca + formulario. */
export default function AuthShell({
  titulo,
  subtitulo,
  children,
}: {
  titulo: string
  subtitulo: string
  children: ReactNode
}) {
  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      {/* Panel de marca */}
      <div className="relative hidden flex-col justify-between bg-brand-900 p-12 text-white lg:flex">
        <div className="flex items-center gap-2 font-semibold">
          <span className="grid h-9 w-9 place-items-center rounded-lg bg-white/15 text-sm font-bold">
            SR
          </span>
          Salas &amp; Reuniones
        </div>
        <div>
          <h1 className="max-w-md text-4xl font-semibold leading-tight">
            Reserva el espacio perfecto para tu próxima reunión.
          </h1>
          <p className="mt-4 max-w-md text-brand-100">
            Encuentra salas disponibles, consulta su capacidad y reserva en segundos.
          </p>
        </div>
        <p className="text-sm text-brand-200">© {ANIO} Salas &amp; Reuniones</p>
      </div>

      {/* Formulario */}
      <div className="flex items-center justify-center bg-canvas px-4 py-12 sm:px-6">
        <div className="w-full max-w-sm">
          <div className="mb-8">
            <h2 className="text-2xl font-semibold text-ink">{titulo}</h2>
            <p className="mt-1 text-sm text-muted">{subtitulo}</p>
          </div>
          {children}
        </div>
      </div>
    </div>
  )
}
