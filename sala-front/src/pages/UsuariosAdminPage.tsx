import Placeholder from '../components/ui/Placeholder'

export default function UsuariosAdminPage() {
  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold text-ink">Gestión de usuarios</h1>
      <Placeholder
        etapa="Etapa D — próxima entrega"
        titulo="Usuarios (solo ADMIN)"
        descripcion="Listado de usuarios con su estado, y acciones de bloquear/desbloquear y restablecer contraseña."
      />
    </div>
  )
}
