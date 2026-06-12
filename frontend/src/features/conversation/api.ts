import { httpClient } from '../../shared/api/httpClient'
import type { ApiResponse } from '../../shared/api/types'
import type { Conversation } from './types'

export async function getConversations() {
  const response =
    await httpClient.get<ApiResponse<Conversation[]>>('/conversations')
  return response.data.data
}

export async function getConversation(id: number) {
  const response = await httpClient.get<ApiResponse<Conversation>>(
    `/conversations/${id}`,
  )
  return response.data.data
}

export async function createDirectConversation(username: string) {
  const response = await httpClient.post<ApiResponse<Conversation>>(
    '/conversations/direct',
    { username },
  )
  return response.data.data
}

export async function createGroupConversation(
  title: string,
  usernames: string[],
) {
  const response = await httpClient.post<ApiResponse<Conversation>>(
    '/conversations/group',
    { title, usernames },
  )
  return response.data.data
}

export async function markRead(
  conversationId: number,
  lastReadMessageId: number,
) {
  const response = await httpClient.post(
    `/conversations/${conversationId}/read`,
    { lastReadMessageId },
  )
  return response.data.data
}
