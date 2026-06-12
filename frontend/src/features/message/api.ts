import { httpClient } from '../../shared/api/httpClient'
import type { ApiResponse } from '../../shared/api/types'
import type { Attachment, ChatMessage, MessagePage } from './types'

export async function getMessages(
  conversationId: number,
  params: {
    beforeMessageId?: number
    afterMessageId?: number
    limit?: number
  } = {},
) {
  const response = await httpClient.get<ApiResponse<MessagePage>>(
    `/conversations/${conversationId}/messages`,
    { params },
  )
  return response.data.data
}

export async function uploadAttachment(file: File) {
  const form = new FormData()
  form.append('file', file)
  const response = await httpClient.post<ApiResponse<Attachment>>(
    '/attachments',
    form,
  )
  return response.data.data
}

export async function editMessage(
  conversationId: number,
  messageId: number,
  content: string,
) {
  const response = await httpClient.patch<ApiResponse<ChatMessage>>(
    `/conversations/${conversationId}/messages/${messageId}`,
    { content },
  )
  return response.data.data
}

export async function deleteMessage(
  conversationId: number,
  messageId: number,
) {
  const response = await httpClient.delete<ApiResponse<ChatMessage>>(
    `/conversations/${conversationId}/messages/${messageId}`,
  )
  return response.data.data
}

export async function toggleReaction(
  conversationId: number,
  messageId: number,
  reaction: string,
) {
  const response = await httpClient.put<ApiResponse<ChatMessage>>(
    `/conversations/${conversationId}/messages/${messageId}/reactions`,
    { reaction },
  )
  return response.data.data
}
