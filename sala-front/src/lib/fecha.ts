/** Rellena a 2 dígitos. */
function p2(n: number): string {
  return String(n).padStart(2, '0')
}

/**
 * Combina una fecha (YYYY-MM-DD) y una hora (HH:mm) locales y devuelve un
 * OffsetDateTime ISO-8601 con el offset local del navegador, p. ej.
 * `2026-12-20T10:00:00-03:00`. El backend evalúa el horario permitido sobre la
 * hora local del offset enviado, así que conviene mandar el offset del usuario.
 */
export function aOffsetIso(fecha: string, hora: string): string {
  const d = new Date(`${fecha}T${hora}:00`)
  const tz = -d.getTimezoneOffset() // minutos al este de UTC
  const signo = tz >= 0 ? '+' : '-'
  const abs = Math.abs(tz)
  return (
    `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())}` +
    `T${p2(d.getHours())}:${p2(d.getMinutes())}:00` +
    `${signo}${p2(Math.floor(abs / 60))}:${p2(abs % 60)}`
  )
}

/** Fecha de hoy en formato YYYY-MM-DD (local), útil como mínimo de un input date. */
export function hoyIso(): string {
  const d = new Date()
  return `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())}`
}

const fmtFecha = new Intl.DateTimeFormat('es', { dateStyle: 'medium' })
const fmtHora = new Intl.DateTimeFormat('es', { hour: '2-digit', minute: '2-digit' })

/** Muestra un ISO con offset como "20 dic 2026, 10:00". */
export function mostrarFechaHora(iso: string): string {
  const d = new Date(iso)
  return `${fmtFecha.format(d)}, ${fmtHora.format(d)}`
}

/** Muestra solo el rango horario "10:00 – 11:00". */
export function mostrarRangoHoras(inicio: string, fin: string): string {
  return `${fmtHora.format(new Date(inicio))} – ${fmtHora.format(new Date(fin))}`
}
