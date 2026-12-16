import { type FormEvent, useMemo, useState } from 'react'
import { mensajeDeError } from '../../../api/errors'
import type { Sala } from '../../../api/types'
import Alert from '../../../components/ui/Alert'
import Button from '../../../components/ui/Button'
import Modal from '../../../components/ui/Modal'
import { useAuth } from '../../auth/useAuth'
import { aOffsetIso, hoyIso, mostrarRangoHoras } from '../../../lib/fecha'
import { useCrearReserva } from '../../reservas/queries'

// Franja permitida por el backend: 09:00–18:00 (reglas de negocio de la reserva).
function franjas(): string[] {
  const out: string[] = []
  for (let h = 9; h <= 18; h++) {
    out.push(`${String(h).padStart(2, '0')}:00`)
    if (h < 18) out.push(`${String(h).padStart(2, '0')}:30`)
  }
  return out
}

interface Props {
  sala: Sala | null
  onCerrar: () => void
}

export default function ReservaModal({ sala, onCerrar }: Props) {
  const { username } = useAuth()
  const mutacion = useCrearReserva()
  const slots = useMemo(() => franjas(), [])

  const [fecha, setFecha] = useState(hoyIso())
  const [inicio, setInicio] = useState('09:00')
  const [fin, setFin] = useState('10:00')
  const [responsable, setResponsable] = useState(username ?? '')

  if (!sala) return null

  // Validación client-side (el backend es la fuente de verdad; esto solo guía).
  const minutos = (hhmm: string) => {
    const [h, m] = hhmm.split(':').map(Number)
    return h * 60 + m
  }
  const duracion = minutos(fin) - minutos(inicio)
  let aviso: string | null = null
  if (duracion <= 0) aviso = 'La hora de fin debe ser posterior a la de inicio.'
  else if (duracion > 240) aviso = 'La reserva no puede superar 4 horas.'

  const enviar = (e: FormEvent) => {
    e.preventDefault()
    if (aviso) return
    mutacion.mutate({
      salaId: sala.id,
      responsable: responsable.trim(),
      inicio: aOffsetIso(fecha, inicio),
      fin: aOffsetIso(fecha, fin),
    })
  }

  const exito = mutacion.isSuccess

  return (
    <Modal
      abierto={!!sala}
      onCerrar={onCerrar}
      titulo={`Reservar · ${sala.nombre}`}
      footer={
        exito ? (
          <Button onClick={onCerrar}>Listo</Button>
        ) : (
          <>
            <Button variante="secondary" onClick={onCerrar} type="button">
              Cancelar
            </Button>
            <Button type="submit" form="form-reserva" cargando={mutacion.isPending} disabled={!!aviso}>
              Confirmar reserva
            </Button>
          </>
        )
      }
    >
      {exito ? (
        <Alert tipo="success">
          Reserva confirmada para el {fecha} de {mostrarRangoHoras(aOffsetIso(fecha, inicio), aOffsetIso(fecha, fin))}.
        </Alert>
      ) : (
        <form id="form-reserva" onSubmit={enviar} className="flex flex-col gap-4">
          {mutacion.isError && <Alert tipo="error">{mensajeDeError(mutacion.error)}</Alert>}

          <div className="flex flex-col gap-1.5">
            <label htmlFor="fecha" className="text-sm font-medium text-ink">
              Fecha
            </label>
            <input
              id="fecha"
              type="date"
              min={hoyIso()}
              value={fecha}
              onChange={(e) => setFecha(e.target.value)}
              className="rounded-xl border border-stone-300 bg-white px-3.5 py-2.5 text-sm text-ink outline-none focus:border-brand-600 focus:ring-2 focus:ring-brand-600/20"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div className="flex flex-col gap-1.5">
              <label htmlFor="inicio" className="text-sm font-medium text-ink">
                Inicio
              </label>
              <select
                id="inicio"
                value={inicio}
                onChange={(e) => setInicio(e.target.value)}
                className="rounded-xl border border-stone-300 bg-white px-3.5 py-2.5 text-sm text-ink outline-none focus:border-brand-600 focus:ring-2 focus:ring-brand-600/20"
              >
                {slots.slice(0, -1).map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>
            <div className="flex flex-col gap-1.5">
              <label htmlFor="fin" className="text-sm font-medium text-ink">
                Fin
              </label>
              <select
                id="fin"
                value={fin}
                onChange={(e) => setFin(e.target.value)}
                className="rounded-xl border border-stone-300 bg-white px-3.5 py-2.5 text-sm text-ink outline-none focus:border-brand-600 focus:ring-2 focus:ring-brand-600/20"
              >
                {slots.slice(1).map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="flex flex-col gap-1.5">
            <label htmlFor="responsable" className="text-sm font-medium text-ink">
              Responsable
            </label>
            <input
              id="responsable"
              required
              maxLength={150}
              value={responsable}
              onChange={(e) => setResponsable(e.target.value)}
              className="rounded-xl border border-stone-300 bg-white px-3.5 py-2.5 text-sm text-ink outline-none focus:border-brand-600 focus:ring-2 focus:ring-brand-600/20"
            />
          </div>

          {aviso && <p className="text-xs text-red-600">{aviso}</p>}
          <p className="text-xs text-muted">Horario permitido: 09:00 a 18:00, máximo 4 horas.</p>
        </form>
      )}
    </Modal>
  )
}
