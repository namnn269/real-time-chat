import { useEffect } from 'react'
import {
  BrowserRouter,
  Navigate,
  Route,
  Routes,
  useLocation,
} from 'react-router-dom'
import { Providers } from './providers'
import { queryClient } from './queryClient'
import { LoginPage } from '../features/auth/LoginPage'
import { RegisterPage } from '../features/auth/RegisterPage'
import { useAuthStore } from '../features/auth/store'
import { ChatPage } from '../features/chat/ChatPage'
import { useRealtimeStore } from '../features/realtime/realtimeStore'
import { refreshAuthSession } from '../shared/api/httpClient'

function Protected({ children }: { children: React.ReactNode }) {
  const token = useAuthStore((state) => state.token)
  const location = useLocation()
  return token ? (
    children
  ) : (
    <Navigate to="/login" state={{ from: location.pathname }} replace />
  )
}

function AppRoutes() {
  const clear = useAuthStore((state) => state.clear)
  const expiresAt = useAuthStore((state) => state.expiresAt)
  useEffect(() => {
    const unauthorized = () => {
      clear()
      useRealtimeStore.getState().clear()
      queryClient.clear()
    }
    window.addEventListener('chat:unauthorized', unauthorized)
    return () => window.removeEventListener('chat:unauthorized', unauthorized)
  }, [clear])

  useEffect(() => {
    if (!expiresAt) return
    const delay = Math.max(1_000, expiresAt - Date.now() - 60_000)
    const timeout = window.setTimeout(() => {
      void refreshAuthSession().catch(() => {
        clear()
        useRealtimeStore.getState().clear()
        queryClient.clear()
      })
    }, delay)
    return () => window.clearTimeout(timeout)
  }, [clear, expiresAt])

  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route
        path="/chat/:conversationId?"
        element={
          <Protected>
            <ChatPage />
          </Protected>
        }
      />
      <Route path="*" element={<Navigate to="/chat" replace />} />
    </Routes>
  )
}

export function App() {
  return (
    <Providers>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </Providers>
  )
}
