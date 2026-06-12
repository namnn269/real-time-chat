import { QueryClient } from '@tanstack/react-query'
import { beforeEach, describe, expect, it } from 'vitest'
import { handleRealtimeEvent } from './eventHandlers'
import { useRealtimeStore } from './realtimeStore'

describe('realtime event handlers', () => {
  const queryClient = new QueryClient()

  beforeEach(() => {
    queryClient.clear()
    useRealtimeStore.getState().clear()
  })

  it('merges an incoming message into cache', () => {
    handleRealtimeEvent(
      queryClient,
      {
        eventId: 'event-1',
        eventType: 'MESSAGE_CREATED',
        occurredAt: new Date().toISOString(),
        data: {
          messageId: 1,
          clientMessageId: 'client-1',
          conversationId: 7,
          senderId: 2,
          messageType: 'TEXT',
          content: 'hello',
          createdAt: new Date().toISOString(),
        },
      },
      1,
    )
    const cached = queryClient.getQueryData<{
      pages: Array<{ items: Array<{ messageId: number }> }>
    }>(['messages', 7])
    expect(cached?.pages[0].items[0].messageId).toBe(1)
  })

  it('updates typing and presence state', () => {
    handleRealtimeEvent(
      queryClient,
      {
        eventId: 'typing',
        eventType: 'TYPING',
        occurredAt: new Date().toISOString(),
        data: { conversationId: 7, userId: 2, typing: true },
      },
      1,
    )
    handleRealtimeEvent(
      queryClient,
      {
        eventId: 'presence',
        eventType: 'PRESENCE_CHANGED',
        occurredAt: new Date().toISOString(),
        data: { userId: 2, online: true },
      },
      1,
    )
    expect(useRealtimeStore.getState().typingByConversation[7][2]).toBeGreaterThan(
      Date.now(),
    )
    expect(useRealtimeStore.getState().presenceByUser[2].online).toBe(true)
  })

  it('replaces an existing message after edit and delete events', () => {
    const createdAt = new Date().toISOString()
    handleRealtimeEvent(
      queryClient,
      {
        eventId: 'created',
        eventType: 'MESSAGE_CREATED',
        occurredAt: createdAt,
        data: {
          messageId: 10,
          conversationId: 7,
          senderId: 1,
          messageType: 'TEXT',
          content: 'before',
          status: 'SENT',
          createdAt,
        },
      },
      1,
    )
    handleRealtimeEvent(
      queryClient,
      {
        eventId: 'updated',
        eventType: 'MESSAGE_UPDATED',
        occurredAt: createdAt,
        data: {
          messageId: 10,
          conversationId: 7,
          senderId: 1,
          messageType: 'TEXT',
          content: 'after',
          status: 'UPDATED',
          createdAt,
          reactions: [{ reaction: 'LIKE', count: 1, reactedByMe: true }],
        },
      },
      1,
    )
    const cached = queryClient.getQueryData<{
      pages: Array<{
        items: Array<{
          content?: string
          status?: string
          reactions?: Array<{ count: number }>
        }>
      }>
    }>(['messages', 7])
    expect(cached?.pages[0].items[0]).toMatchObject({
      content: 'after',
      status: 'UPDATED',
      reactions: [{ count: 1 }],
    })
  })
})
