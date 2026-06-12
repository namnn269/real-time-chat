import { describe, expect, it } from 'vitest'
import { mergeIncomingMessage } from './mergeIncomingMessage'
import type { ChatMessage } from './types'

const pending: ChatMessage = {
  clientMessageId: 'client-1',
  conversationId: 10,
  senderId: 1,
  messageType: 'TEXT',
  content: 'hello',
  deliveryStatus: 'SENDING',
  createdAt: '2026-06-11T10:00:00Z',
}

describe('mergeIncomingMessage', () => {
  it('replaces an optimistic message by clientMessageId', () => {
    const incoming = {
      ...pending,
      messageId: 42,
      deliveryStatus: 'SENT' as const,
    }
    expect(mergeIncomingMessage([pending], incoming)).toEqual([incoming])
  })

  it('updates an existing server message without duplicating it', () => {
    const existing = { ...pending, messageId: 42, deliveryStatus: 'SENT' as const }
    const updated = { ...existing, content: 'updated' }
    expect(mergeIncomingMessage([existing], updated)).toEqual([updated])
  })

  it('appends and orders unseen messages by id', () => {
    const second = { ...pending, messageId: 2, clientMessageId: '2' }
    const first = { ...pending, messageId: 1, clientMessageId: '1' }
    expect(mergeIncomingMessage([second], first).map((item) => item.messageId)).toEqual([
      1, 2,
    ])
  })
})
