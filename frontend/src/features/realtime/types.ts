export type RealtimeEvent<T = unknown> = {
  eventId: string
  eventType:
    | 'MESSAGE_CREATED'
    | 'MESSAGE_UPDATED'
    | 'MESSAGE_DELETED'
    | 'CONVERSATION_UPDATED'
    | 'TYPING'
    | 'READ_RECEIPT'
    | 'PRESENCE_CHANGED'
    | 'ERROR'
  occurredAt: string
  data: T
}
