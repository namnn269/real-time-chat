import type { User } from '../../shared/api/types'

export type DeliveryStatus = 'SENDING' | 'SENT' | 'READ' | 'FAILED'

export type Attachment = {
  id: number
  fileName: string
  contentType: string
  sizeBytes: number
  type: 'IMAGE' | 'FILE'
  url: string
}

export type ReactionSummary = {
  reaction: 'LIKE' | 'LOVE' | 'LAUGH' | 'WOW' | 'SAD' | 'CLAP'
  count: number
  reactedByMe: boolean
  userIds?: number[]
}

export type ChatMessage = {
  messageId?: number
  clientMessageId?: string
  conversationId: number
  senderId: number
  sender?: User
  messageType: 'TEXT' | 'IMAGE' | 'FILE' | 'SYSTEM'
  content?: string
  status?: 'SENT' | 'UPDATED' | 'DELETED'
  deliveryStatus?: DeliveryStatus
  replyToMessageId?: number
  attachments?: Attachment[]
  reactions?: ReactionSummary[]
  createdAt: string
  updatedAt?: string
  editedAt?: string
  deletedAt?: string
}

export type MessagePage = {
  items: ChatMessage[]
  hasMore: boolean
}
