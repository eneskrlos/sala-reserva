import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import AppLayout from '../components/layout/AppLayout'
import LoginPage from '../pages/LoginPage'
import RegisterPage from '../pages/RegisterPage'
import SalasPage from '../pages/SalasPage'
import ReservasAdminPage from '../pages/ReservasAdminPage'
import UsuariosAdminPage from '../pages/UsuariosAdminPage'
import NotFoundPage from '../pages/NotFoundPage'
import ProtectedRoute from './ProtectedRoute'
import RoleRoute from './RoleRoute'

export default function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        {/* Públicas */}
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />

        {/* Autenticadas */}
        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route path="/salas" element={<SalasPage />} />

            {/* Solo ADMIN */}
            <Route element={<RoleRoute permitidos={['ADMIN']} />}>
              <Route path="/reservas" element={<ReservasAdminPage />} />
              <Route path="/usuarios" element={<UsuariosAdminPage />} />
            </Route>
          </Route>
        </Route>

        <Route path="/" element={<Navigate to="/salas" replace />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </BrowserRouter>
  )
}
