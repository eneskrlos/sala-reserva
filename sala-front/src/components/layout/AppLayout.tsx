import { Outlet } from 'react-router-dom'
import Navbar from './Navbar'

/** Marco de las vistas autenticadas: barra superior + contenido. */
export default function AppLayout() {
  return (
    <div className="min-h-screen bg-canvas">
      <Navbar />
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <Outlet />
      </main>
    </div>
  )
}
