import type { InfiniteData, QueryClient } from '@tanstack/react-query'
import type { Conversation } from '../conversation/types'
import { mergeIncomingMessage } from '../message/mergeIncomingMessage'
import type { ChatMessage, MessagePage } from '../message/types'
import { useRealtimeStore } from './realtimeStore'
import type { RealtimeEvent } from './types'

export function mergeIntoMessageCache(
  queryClient: QueryClient,
  incoming: ChatMessage,
) {
  queryClient.setQueryData<InfiniteData<MessagePage>>(
    ['messages', incoming.conversationId],
    (existing) => {
      if (!existing) {
        return {
          pageParams: [undefined],
          pages: [{ items: [incoming], hasMore: false }],
        }
      }
      const pages = [...existing.pages]
      pages[0] = {
        ...pages[0],
        items: mergeIncomingMessage(pages[0].items, incoming),
      }
      return { ...existing, pages }
    },
  )
}

export function handleRealtimeEvent(
  queryClient: QueryClient,
  event: RealtimeEvent,
  currentUserId: number,
) {
  if (event.eventType === 'MESSAGE_CREATED') {
    const message = event.data as ChatMessage
    mergeIntoMessageCache(queryClient, {
      ...message,
      deliveryStatus: 'SENT',
    })
    void queryClient.invalidateQueries({ queryKey: ['conversations'] })
    return
  }

  if (
    event.eventType === 'MESSAGE_UPDATED' ||
    event.eventType === 'MESSAGE_DELETED'
  ) {
    const incoming = event.data as ChatMessage
    const message = {
      ...incoming,
      reactions: incoming.reactions?.map((reaction) => ({
        ...reaction,
        reactedByMe: reaction.userIds?.includes(currentUserId) ?? false,
      })),
    }
    mergeIntoMessageCache(queryClient, message)
    void queryClient.invalidateQueries({ queryKey: ['conversations'] })
    return
  }

  if (event.eventType === 'CONVERSATION_UPDATED') {
    void queryClient.invalidateQueries({ queryKey: ['conversations'] })
    return
  }

  if (event.eventType === 'TYPING') {
    const data = event.data as {
      conversationId: number
      userId: number
      typing: boolean
    }
    useRealtimeStore
      .getState()
      .setTyping(data.conversationId, data.userId, data.typing)
    return
  }

  if (event.eventType === 'PRESENCE_CHANGED') {
    const data = event.data as {
      userId: number
      online: boolean
      lastSeenAt?: string
    }
    useRealtimeStore
      .getState()
      .setPresence(data.userId, data.online, data.lastSeenAt)
    return
  }

  if (event.eventType === 'READ_RECEIPT') {
    const data = event.data as {
      conversationId: number
      userId: number
      lastReadMessageId: number
    }
    if (data.userId !== currentUserId) {
      queryClient.setQueryData<InfiniteData<MessagePage>>(
        ['messages', data.conversationId],
        (existing) =>
          existing && {
            ...existing,
            pages: existing.pages.map((page) => ({
              ...page,
              items: page.items.map((message) =>
                message.senderId === currentUserId &&
                message.messageId != null &&
                message.messageId <= data.lastReadMessageId
                  ? { ...message, deliveryStatus: 'READ' as const }
                  : message,
              ),
            })),
          },
      )
    }
    queryClient.setQueryData<Conversation[]>(
      ['conversations'],
      (existing) =>
        existing?.map((conversation) =>
          conversation.id === data.conversationId &&
          data.userId === currentUserId
            ? { ...conversation, unreadCount: 0 }
            : conversation,
        ),
    )
    return
  }

  if (event.eventType === 'ERROR') {
    const data = event.data as { message?: string }
    useRealtimeStore.getState().setError(data.message ?? 'Realtime error')
  }
}
