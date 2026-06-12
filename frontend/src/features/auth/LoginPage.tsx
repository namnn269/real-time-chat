import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { login } from './api'
import { useAuthStore } from './store'
import { Button } from '../../shared/components/Button'
import { Input } from '../../shared/components/Input'

export function LoginPage() {
  const token = useAuthStore((state) => state.token)
  const setSession = useAuthStore((state) => state.setSession)
  const navigate = useNavigate()
  const location = useLocation()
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
      const response = await login(username, password)
      setSession(
        response.accessToken,
        response.refreshToken,
        response.expiresIn,
        response.sessionId,
        response.user,
      )
      navigate((location.state as { from?: string } | null)?.from ?? '/chat')
    } catch {
      setError('Login failed. Check your username and password.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthShell title="Welcome back" subtitle="Your conversations are waiting.">
      <form className="space-y-4" onSubmit={submit}>
        <Input
          aria-label="Username"
          placeholder="Username"
          value={username}
          onChange={(event) => setUsername(event.target.value)}
          required
        />
        <Input
          aria-label="Password"
          placeholder="Password"
          type="password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          required
        />
        {error && <p className="text-sm text-red-600">{error}</p>}
        <Button className="w-full" disabled={submitting}>
          {submitting ? 'Signing in...' : 'Sign in'}
        </Button>
      </form>
      <p className="mt-6 text-center text-sm text-black/60">
        New here?{' '}
        <Link className="font-semibold text-teal" to="/register">
          Create an account
        </Link>
      </p>
    </AuthShell>
  )
}

export function AuthShell({
  title,
  subtitle,
  children,
}: {
  title: string
  subtitle: string
  children: React.ReactNode
}) {
  return (
    <main className="grid min-h-screen place-items-center bg-canvas p-5">
      <section className="w-full max-w-md overflow-hidden rounded-[2rem] border border-black/10 bg-white shadow-2xl shadow-black/10">
        <div className="bg-ink p-8 text-white">
          <div className="mb-12 text-sm font-black uppercase tracking-[0.28em] text-accent">
            Relay
          </div>
          <h1 className="text-4xl font-black tracking-tight">{title}</h1>
          <p className="mt-2 text-white/60">{subtitle}</p>
        </div>
        <div className="p-8">{children}</div>
      </section>
    </main>
  )
}
