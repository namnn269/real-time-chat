import axios from 'axios'
import { useAuthStore } from '../../features/auth/store'
import type { AuthResponse } from '../../features/auth/api'
import type { ApiResponse } from './types'

export const httpClient = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? '/api',
  timeout: 15_000,
})

const refreshClient = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? '/api',
  timeout: 15_000,
})

let refreshPromise: Promise<string> | null = null

httpClient.interceptors.request.use((config) => {
  const token = useAuthStore.getState().token
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

httpClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config as
      | (typeof error.config & { _retried?: boolean })
      | undefined
    const isAuthEndpoint =
      typeof original?.url === 'string' &&
      ['/auth/login', '/auth/register', '/auth/refresh'].some((path) =>
        original.url?.endsWith(path),
      )
    if (
      error.response?.status === 401 &&
      original &&
      !original._retried &&
      !isAuthEndpoint
    ) {
      original._retried = true
      try {
        const accessToken = await refreshAuthSession()
        original.headers.Authorization = `Bearer ${accessToken}`
        return httpClient.request(original)
      } catch {
        clearSession()
      }
    }
    return Promise.reject(error)
  },
)

export async function refreshAuthSession() {
  if (refreshPromise) return refreshPromise
  const state = useAuthStore.getState()
  if (!state.refreshToken) {
    throw new Error('Refresh token is unavailable')
  }
  refreshPromise = refreshClient
    .post<ApiResponse<AuthResponse>>('/auth/refresh', {
      refreshToken: state.refreshToken,
      deviceName: `${navigator.platform || 'Web'} browser`,
    })
    .then((response) => {
      const session = response.data.data
      useAuthStore
        .getState()
        .setSession(
          session.accessToken,
          session.refreshToken,
          session.expiresIn,
          session.sessionId,
          session.user,
        )
      return session.accessToken
    })
    .finally(() => {
      refreshPromise = null
    })
  return refreshPromise
}

function clearSession() {
  useAuthStore.getState().clear()
  window.dispatchEvent(new Event('chat:unauthorized'))
}
