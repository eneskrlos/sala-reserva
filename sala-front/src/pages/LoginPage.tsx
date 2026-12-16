import { useMutation } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { login } from '../api/auth'
import { mensajeDeError } from '../api/errors'
import type { AuthResponse } from '../api/types'
import AuthShell from '../components/layout/AuthShell'
import Alert from '../components/ui/Alert'
import Button from '../components/ui/Button'
import Input from '../components/ui/Input'
import { useAuth } from '../features/auth/useAuth'

export default function LoginPage() {
  const { isAuthenticated, iniciarSesion } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')

  const destino = (location.state as { from?: { pathname: string } } | null)?.from?.pathname

  const mutacion = useMutation({
    mutationFn: login,
    onSuccess: (resp: AuthResponse) => {
      iniciarSesion(resp)
      navigate(destino ?? '/salas', { replace: true })
    },
  })

  if (isAuthenticated) return <Navigate to="/salas" replace />

  const enviar = (e: FormEvent) => {
    e.preventDefault()
    mutacion.mutate({ username: username.trim(), password })
  }

  return (
    <AuthShell titulo="Iniciar sesión" subtitulo="Accede con tu usuario y contraseña.">
      <form onSubmit={enviar} className="flex flex-col gap-4">
        {mutacion.isError && <Alert tipo="error">{mensajeDeError(mutacion.error)}</Alert>}
        <Input
          label="Usuario"
          name="username"
          autoComplete="username"
          required
          value={username}
          onChange={(e) => setUsername(e.target.value)}
        />
        <Input
          label="Contraseña"
          name="password"
          type="password"
          autoComplete="current-password"
          required
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <Button type="submit" cargando={mutacion.isPending} className="mt-2 w-full">
          Entrar
        </Button>
      </form>
      <p className="mt-6 text-center text-sm text-muted">
        ¿No tienes cuenta?{' '}
        <Link to="/register" className="font-semibold text-brand-700 hover:underline">
          Regístrate
        </Link>
      </p>
    </AuthShell>
  )
}
