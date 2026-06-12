import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { register } from './api'
import { useAuthStore } from './store'
import { Button } from '../../shared/components/Button'
import { Input } from '../../shared/components/Input'
import { AuthShell } from './LoginPage'

export function RegisterPage() {
  const token = useAuthStore((state) => state.token)
  const setSession = useAuthStore((state) => state.setSession)
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  if (token) return <Navigate to="/chat" replace />

  async function submit(event: FormEvent) {
    event.preventDefault()
    setSubmitting(true)
    setError('')
    try {
      const response = await register(username, password)
      setSession(
        response.accessToken,
        response.refreshToken,
        response.expiresIn,
        response.sessionId,
        response.user,
      )
      navigate('/chat')
    } catch {
      setError('Registration failed. Try another username.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthShell title="Join Relay" subtitle="A calm place for fast conversation.">
      <form className="space-y-4" onSubmit={submit}>
        <Input
          aria-label="Username"
          placeholder="Username (3-100 characters)"
          minLength={3}
          value={username}
          onChange={(event) => setUsername(event.target.value)}
          required
        />
        <Input
          aria-label="Password"
          placeholder="Password (6-72 characters)"
          type="password"
          minLength={6}
          maxLength={72}
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          required
        />
        {error && <p className="text-sm text-red-600">{error}</p>}
        <Button className="w-full" disabled={submitting}>
          {submitting ? 'Creating...' : 'Create account'}
        </Button>
      </form>
      <p className="mt-6 text-center text-sm text-black/60">
        Already registered?{' '}
        <Link className="font-semibold text-teal" to="/login">
          Sign in
        </Link>
      </p>
    </AuthShell>
  )
}
