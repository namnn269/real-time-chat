import { useEffect, useRef } from 'react'
import type { ChatMessage } from './types'
import { MessageBubble } from './MessageBubble'

export function MessageList({
  messages,
  currentUserId,
  hasMore,
  loadingMore,
  loadMore,
  retry,
  edit,
  remove,
  react,
}: {
  messages: ChatMessage[]
  currentUserId: number
  hasMore: boolean
  loadingMore: boolean
  loadMore: () => void
  retry: (message: ChatMessage) => void
  edit: (message: ChatMessage, content: string) => void
  remove: (message: ChatMessage) => void
  react: (message: ChatMessage, reaction: string) => void
}) {
  const containerRef = useRef<HTMLDivElement>(null)
  const lastId = messages.at(-1)?.messageId

  useEffect(() => {
    containerRef.current?.scrollTo({
      top: containerRef.current.scrollHeight,
      behavior: 'smooth',
    })
  }, [lastId])

  return (
    <div
      ref={containerRef}
      className="flex-1 overflow-y-auto bg-canvas px-5 py-5"
      onScroll={(event) => {
        if (
          event.currentTarget.scrollTop < 80 &&
          hasMore &&
          !loadingMore
        ) {
          loadMore()
        }
      }}
    >
      {loadingMore && (
        <p className="pb-3 text-center text-xs text-black/40">
          Loading earlier messages...
        </p>
      )}
      {!messages.length && (
        <div className="grid h-full place-items-center text-sm text-black/35">
          Say hello. This is the beginning.
        </div>
      )}
      <div className="space-y-4">
        {messages.map((message) => (
          <MessageBubble
            key={message.messageId ?? message.clientMessageId}
            message={message}
            mine={message.senderId === currentUserId}
            onRetry={retry}
            onEdit={edit}
            onDelete={remove}
            onReact={react}
          />
        ))}
      </div>
    </div>
  )
}
