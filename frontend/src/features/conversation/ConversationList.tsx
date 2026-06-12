import type { Conversation } from './types'
import type { User } from '../../shared/api/types'
import { ConversationItem } from './ConversationItem'

export function ConversationList({
  conversations,
  currentUser,
  activeId,
  onSelect,
}: {
  conversations: Conversation[]
  currentUser: User
  activeId?: number
  onSelect: (id: number) => void
}) {
  if (!conversations.length) {
    return (
      <p className="px-4 py-12 text-center text-sm text-black/40">
        Start a direct or group conversation.
      </p>
    )
  }
  return (
    <div className="space-y-1">
      {conversations.map((conversation) => (
        <ConversationItem
          key={conversation.id}
          conversation={conversation}
          currentUser={currentUser}
          active={activeId === conversation.id}
          onClick={() => onSelect(conversation.id)}
        />
      ))}
    </div>
  )
}
