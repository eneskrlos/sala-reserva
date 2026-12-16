import type { ReactNode } from 'react'

interface Props {
  tipo?: 'error' | 'success' | 'info'
  children: ReactNode
}

const estilos = {
  error: 'bg-red-50 text-red-800 border-red-200',
  success: 'bg-brand-50 text-brand-800 border-brand-200',
  info: 'bg-stone-50 text-stone-700 border-stone-200',
}

export default function Alert({ tipo = 'info', children }: Props) {
  return (
    <div
      role={tipo === 'error' ? 'alert' : 'status'}
      className={`rounded-xl border px-3.5 py-2.5 text-sm ${estilos[tipo]}`}
    >
      {children}
    </div>
  )
}
