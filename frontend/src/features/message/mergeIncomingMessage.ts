import type { ChatMessage } from './types'

function sortMessages(messages: ChatMessage[]) {
  return [...messages].sort((left, right) => {
    if (left.messageId != null && right.messageId != null) {
      return left.messageId - right.messageId
    }
    if (left.messageId != null) return -1
    if (right.messageId != null) return 1
    return Date.parse(left.createdAt) - Date.parse(right.createdAt)
  })
}

export function mergeIncomingMessage(
  existingMessages: ChatMessage[],
  incomingMessage: ChatMessage,
) {
  const byId =
    incomingMessage.messageId == null
      ? -1
      : existingMessages.findIndex(
          (message) => message.messageId === incomingMessage.messageId,
        )
  if (byId >= 0) {
    const next = [...existingMessages]
    next[byId] = { ...next[byId], ...incomingMessage }
    return sortMessages(next)
  }

  const byClientId = incomingMessage.clientMessageId
    ? existingMessages.findIndex(
        (message) =>
          message.clientMessageId === incomingMessage.clientMessageId,
      )
    : -1
  if (byClientId >= 0) {
    const next = [...existingMessages]
    next[byClientId] = { ...next[byClientId], ...incomingMessage }
    return sortMessages(next)
  }

  return sortMessages([...existingMessages, incomingMessage])
}
