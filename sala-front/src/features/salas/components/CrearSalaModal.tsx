import { type FormEvent, useState } from 'react'
import { mensajeDeError } from '../../../api/errors'
import Alert from '../../../components/ui/Alert'
import Button from '../../../components/ui/Button'
import Input from '../../../components/ui/Input'
import Modal from '../../../components/ui/Modal'
import { useCrearSala } from '../queries'

export default function CrearSalaModal({ abierto, onCerrar }: { abierto: boolean; onCerrar: () => void }) {
  const mutacion = useCrearSala()
  const [nombre, setNombre] = useState('')
  const [ubicacion, setUbicacion] = useState('')
  const [capacidad, setCapacidad] = useState('')

  const cerrarYLimpiar = () => {
    setNombre('')
    setUbicacion('')
    setCapacidad('')
    mutacion.reset()
    onCerrar()
  }

  const enviar = (e: FormEvent) => {
    e.preventDefault()
    mutacion.mutate(
      {
        nombre: nombre.trim(),
        ubicacion: ubicacion.trim() || null,
        capacidad: capacidad ? Number(capacidad) : null,
      },
      { onSuccess: cerrarYLimpiar },
    )
  }

  return (
    <Modal
      abierto={abierto}
      onCerrar={cerrarYLimpiar}
      titulo="Nueva sala"
      footer={
        <>
          <Button variante="secondary" type="button" onClick={cerrarYLimpiar}>
            Cancelar
          </Button>
          <Button type="submit" form="form-sala" cargando={mutacion.isPending}>
            Crear sala
          </Button>
        </>
      }
    >
      <form id="form-sala" onSubmit={enviar} className="flex flex-col gap-4">
        {mutacion.isError && <Alert tipo="error">{mensajeDeError(mutacion.error)}</Alert>}
        <Input
          label="Nombre"
          name="nombre"
          required
          maxLength={150}
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
        />
        <Input
          label="Ubicación (opcional)"
          name="ubicacion"
          maxLength={200}
          value={ubicacion}
          onChange={(e) => setUbicacion(e.target.value)}
        />
        <Input
          label="Capacidad (opcional)"
          name="capacidad"
          type="number"
          min={1}
          value={capacidad}
          onChange={(e) => setCapacidad(e.target.value)}
        />
      </form>
    </Modal>
  )
}
