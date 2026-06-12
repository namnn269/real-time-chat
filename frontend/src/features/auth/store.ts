import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import type { User } from '../../shared/api/types'

type AuthState = {
  token: string | null
  refreshToken: string | null
  expiresAt: number | null
  sessionId: number | null
  user: User | null
  setSession: (
    token: string,
    refreshToken: string,
    expiresIn: number,
    sessionId: number,
    user: User,
  ) => void
  clear: () => void
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      token: null,
      refreshToken: null,
      expiresAt: null,
      sessionId: null,
      user: null,
      setSession: (token, refreshToken, expiresIn, sessionId, user) =>
        set({
          token,
          refreshToken,
          expiresAt: Date.now() + expiresIn * 1_000,
          sessionId,
          user,
        }),
      clear: () =>
        set({
          token: null,
          refreshToken: null,
          expiresAt: null,
          sessionId: null,
          user: null,
        }),
    }),
    { name: 'relay-chat-auth' },
  ),
)
