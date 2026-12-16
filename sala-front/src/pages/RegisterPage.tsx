import { useMutation } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { login, register } from '../api/auth'
import { mensajeDeError } from '../api/errors'
import type { AuthResponse, RegisterRequest } from '../api/types'
import AuthShell from '../components/layout/AuthShell'
import Alert from '../components/ui/Alert'
import Button from '../components/ui/Button'
import Input from '../components/ui/Input'
import { useAuth } from '../features/auth/useAuth'

export default function RegisterPage() {
  const { isAuthenticated, iniciarSesion } = useAuth()
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')

  // Registrar crea el usuario (rol USER) pero no devuelve token: encadenamos un login
  // para dejar la sesión iniciada y entrar directamente.
  const mutacion = useMutation({
    mutationFn: async (body: RegisterRequest): Promise<AuthResponse> => {
      await register(body)
      return login(body)
    },
    onSuccess: (resp) => {
      iniciarSesion(resp)
      navigate('/salas', { replace: true })
    },
  })

  if (isAuthenticated) return <Navigate to="/salas" replace />

  const passwordCorta = password.length > 0 && password.length < 6

  const enviar = (e: FormEvent) => {
    e.preventDefault()
    if (passwordCorta) return
    mutacion.mutate({ username: username.trim(), password })
  }

  return (
    <AuthShell titulo="Crear cuenta" subtitulo="Regístrate para reservar salas.">
      <form onSubmit={enviar} className="flex flex-col gap-4">
        {mutacion.isError && <Alert tipo="error">{mensajeDeError(mutacion.error)}</Alert>}
        <Input
          label="Usuario"
          name="username"
          autoComplete="username"
          required
          minLength={3}
          maxLength={100}
          value={username}
          onChange={(e) => setUsername(e.target.value)}
        />
        <Input
          label="Contraseña"
          name="password"
          type="password"
          autoComplete="new-password"
          required
          minLength={6}
          maxLength={72}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={passwordCorta ? 'Mínimo 6 caracteres.' : undefined}
        />
        <Button type="submit" cargando={mutacion.isPending} className="mt-2 w-full">
          Crear cuenta
        </Button>
      </form>
      <p className="mt-6 text-center text-sm text-muted">
        ¿Ya tienes cuenta?{' '}
        <Link to="/login" className="font-semibold text-brand-700 hover:underline">
          Inicia sesión
        </Link>
      </p>
    </AuthShell>
  )
}
