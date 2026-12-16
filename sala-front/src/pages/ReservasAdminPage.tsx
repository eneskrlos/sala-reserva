import Placeholder from '../components/ui/Placeholder'

export default function ReservasAdminPage() {
  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold text-ink">Gestión de reservas</h1>
      <Placeholder
        etapa="Etapa C — próxima entrega"
        titulo="Reservas (solo ADMIN)"
        descripcion="Listado de reservas con filtros (sala, fecha, rango, responsable, estado), orden y paginación, y la acción de cancelar (borrado lógico)."
      />
    </div>
  )
}
