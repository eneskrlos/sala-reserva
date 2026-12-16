import type { Sala } from '../../../api/types'
import Badge from '../../../components/ui/Badge'

export default function SalasTable({ salas }: { salas: Sala[] }) {
  return (
    <div className="overflow-hidden rounded-2xl border border-stone-200 bg-white shadow-sm">
      <table className="w-full text-left text-sm">
        <thead className="border-b border-stone-200 bg-stone-50 text-xs uppercase tracking-wide text-muted">
          <tr>
            <th className="px-4 py-3 font-semibold">Nombre</th>
            <th className="px-4 py-3 font-semibold">Ubicación</th>
            <th className="px-4 py-3 font-semibold">Capacidad</th>
            <th className="px-4 py-3 font-semibold">Estado</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-stone-100">
          {salas.map((sala) => (
            <tr key={sala.id} className="transition hover:bg-stone-50">
              <td className="px-4 py-3 font-medium text-ink">{sala.nombre}</td>
              <td className="px-4 py-3 text-muted">{sala.ubicacion || '—'}</td>
              <td className="px-4 py-3 text-muted">{sala.capacidad ?? '—'}</td>
              <td className="px-4 py-3">
                <Badge tono={sala.activa ? 'verde' : 'rojo'}>
                  {sala.activa ? 'Activa' : 'Inactiva'}
                </Badge>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
