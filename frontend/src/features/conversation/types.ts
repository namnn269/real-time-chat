import type { ChatMessage } from '../message/types'
import type { User } from '../../shared/api/types'

export type Participant = {
  user: User
  role: 'OWNER' | 'ADMIN' | 'MEMBER'
}

export type Conversation = {
  id: number
  type: 'DIRECT' | 'GROUP'
  title: string
  createdAt: string
  updatedAt: string
  lastMessageId?: number
  unreadCount: number
  lastReadMessageId?: number
  participants: Participant[]
  lastMessage?: ChatMessage
}
