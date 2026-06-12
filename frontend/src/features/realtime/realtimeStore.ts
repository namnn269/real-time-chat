import { create } from 'zustand'

export type ConnectionStatus =
  | 'CONNECTING'
  | 'CONNECTED'
  | 'RECONNECTING'
  | 'OFFLINE'
  | 'FAILED'

type RealtimeState = {
  connectionStatus: ConnectionStatus
  activeConversationId: number | null
  typingByConversation: Record<number, Record<number, number>>
  presenceByUser: Record<number, { online: boolean; lastSeenAt?: string }>
  error: string | null
  setConnectionStatus: (status: ConnectionStatus) => void
  setActiveConversation: (id: number | null) => void
  setTyping: (conversationId: number, userId: number, typing: boolean) => void
  setPresence: (userId: number, online: boolean, lastSeenAt?: string) => void
  setError: (error: string | null) => void
  clear: () => void
}

export const useRealtimeStore = create<RealtimeState>((set) => ({
  connectionStatus: navigator.onLine ? 'OFFLINE' : 'FAILED',
  activeConversationId: null,
  typingByConversation: {},
  presenceByUser: {},
  error: null,
  setConnectionStatus: (connectionStatus) => set({ connectionStatus }),
  setActiveConversation: (activeConversationId) => set({ activeConversationId }),
  setTyping: (conversationId, userId, typing) =>
    set((state) => {
      const conversation = {
        ...(state.typingByConversation[conversationId] ?? {}),
      }
      if (typing) conversation[userId] = Date.now() + 4_000
      else delete conversation[userId]
      return {
        typingByConversation: {
          ...state.typingByConversation,
          [conversationId]: conversation,
        },
      }
    }),
  setPresence: (userId, online, lastSeenAt) =>
    set((state) => ({
      presenceByUser: {
        ...state.presenceByUser,
        [userId]: { online, lastSeenAt },
      },
    })),
  setError: (error) => set({ error }),
  clear: () =>
    set({
      connectionStatus: 'OFFLINE',
      activeConversationId: null,
      typingByConversation: {},
      presenceByUser: {},
      error: null,
    }),
}))
