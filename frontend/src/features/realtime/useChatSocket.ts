import { useCallback, useEffect, useRef } from 'react'
import type { Client } from '@stomp/stompjs'
import {
  type InfiniteData,
  useQueryClient,
} from '@tanstack/react-query'
import { useAuthStore } from '../auth/store'
import { getMessages } from '../message/api'
import type { Attachment, ChatMessage, MessagePage } from '../message/types'
import { handleRealtimeEvent, mergeIntoMessageCache } from './eventHandlers'
import { useRealtimeStore } from './realtimeStore'
import { createStompClient } from './stompClient'
import type { RealtimeEvent } from './types'

const sendTimeouts = new Map<string, number>()

function newestMessageId(data?: InfiniteData<MessagePage>) {
  return data?.pages
    .flatMap((page) => page.items)
    .reduce<number | undefined>(
      (latest, message) =>
        message.messageId != null &&
        (latest == null || message.messageId > latest)
          ? message.messageId
          : latest,
      undefined,
    )
}

export function useChatSocket() {
  const token = useAuthStore((state) => state.token)
  const user = useAuthStore((state) => state.user)
  const queryClient = useQueryClient()
  const clientRef = useRef<Client | null>(null)

  useEffect(() => {
    if (!token || !user) return

    const store = useRealtimeStore.getState()
    store.setConnectionStatus('CONNECTING')
    const client = createStompClient(token)
    clientRef.current = client

    const receive = (frame: { body: string }) => {
      const event = JSON.parse(frame.body) as RealtimeEvent
      if (event.eventType === 'MESSAGE_CREATED') {
        const message = event.data as ChatMessage
        if (message.clientMessageId) {
          const timeout = sendTimeouts.get(message.clientMessageId)
          if (timeout) window.clearTimeout(timeout)
          sendTimeouts.delete(message.clientMessageId)
        }
      }
      handleRealtimeEvent(queryClient, event, user.id)
    }

    client.onConnect = async () => {
      store.setConnectionStatus('CONNECTED')
      store.setError(null)
      client.subscribe('/user/queue/messages', receive)
      client.subscribe('/user/queue/conversations', receive)
      client.subscribe('/user/queue/presence', receive)
      client.subscribe('/user/queue/errors', receive)
      await queryClient.invalidateQueries({ queryKey: ['conversations'] })

      const conversationId = useRealtimeStore.getState().activeConversationId
      if (conversationId != null) {
        const cached = queryClient.getQueryData<InfiniteData<MessagePage>>([
          'messages',
          conversationId,
        ])
        const afterMessageId = newestMessageId(cached)
        if (afterMessageId != null) {
          const missed = await getMessages(conversationId, {
            afterMessageId,
            limit: 100,
          })
          missed.items.forEach((message) =>
            mergeIntoMessageCache(queryClient, message),
          )
        }
      }
    }
    client.onWebSocketClose = () => {
      if (client.active) store.setConnectionStatus('RECONNECTING')
      else store.setConnectionStatus('OFFLINE')
    }
    client.onStompError = (frame) => {
      store.setConnectionStatus('FAILED')
      store.setError(frame.headers.message ?? 'WebSocket connection failed')
    }
    client.onWebSocketError = () => {
      store.setConnectionStatus(navigator.onLine ? 'RECONNECTING' : 'OFFLINE')
    }

    const online = () =>
      store.setConnectionStatus(client.connected ? 'CONNECTED' : 'RECONNECTING')
    const offline = () => store.setConnectionStatus('OFFLINE')
    window.addEventListener('online', online)
    window.addEventListener('offline', offline)
    client.activate()

    return () => {
      window.removeEventListener('online', online)
      window.removeEventListener('offline', offline)
      clientRef.current = null
      void client.deactivate()
      store.setConnectionStatus('OFFLINE')
    }
  }, [queryClient, token, user])

  const sendMessage = useCallback(
    (
      conversationId: number,
      content: string,
      clientMessageId: string = crypto.randomUUID(),
      attachments: Attachment[] = [],
    ) => {
      if (!user) return
      const messageType =
        attachments.length === 0
          ? 'TEXT'
          : attachments.every((attachment) => attachment.type === 'IMAGE')
            ? 'IMAGE'
            : 'FILE'
      const optimistic: ChatMessage = {
        clientMessageId,
        conversationId,
        senderId: user.id,
        sender: user,
        messageType,
        content,
        attachments,
        deliveryStatus: 'SENDING',
        createdAt: new Date().toISOString(),
      }
      mergeIntoMessageCache(queryClient, optimistic)
      const client = clientRef.current
      if (!client?.connected) {
        markFailed(queryClient, conversationId, clientMessageId)
        return
      }
      client.publish({
        destination: `/app/conversations/${conversationId}/messages`,
        body: JSON.stringify({
          clientMessageId,
          content,
          messageType,
          replyToMessageId: null,
          attachmentIds: attachments.map((attachment) => attachment.id),
        }),
      })
      const timeout = window.setTimeout(
        () => markFailed(queryClient, conversationId, clientMessageId),
        12_000,
      )
      sendTimeouts.set(clientMessageId, timeout)
      return clientMessageId
    },
    [queryClient, user],
  )

  const sendTyping = useCallback((conversationId: number, typing: boolean) => {
    clientRef.current?.publish({
      destination: `/app/conversations/${conversationId}/typing`,
      body: JSON.stringify({ typing }),
    })
  }, [])

  const sendRead = useCallback((conversationId: number, lastReadMessageId: number) => {
    clientRef.current?.publish({
      destination: `/app/conversations/${conversationId}/read`,
      body: JSON.stringify({ lastReadMessageId }),
    })
  }, [])

  return { sendMessage, sendTyping, sendRead }
}

function markFailed(
  queryClient: ReturnType<typeof useQueryClient>,
  conversationId: number,
  clientMessageId: string,
) {
  queryClient.setQueryData<InfiniteData<MessagePage>>(
    ['messages', conversationId],
    (existing) =>
      existing && {
        ...existing,
        pages: existing.pages.map((page) => ({
          ...page,
          items: page.items.map((message) =>
            message.clientMessageId === clientMessageId && !message.messageId
              ? { ...message, deliveryStatus: 'FAILED' as const }
              : message,
          ),
        })),
      },
  )
}
