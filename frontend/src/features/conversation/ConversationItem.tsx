import type { Conversation } from './types'
import { OnlineStatus } from '../presence/OnlineStatus'
import type { User } from '../../shared/api/types'

export function ConversationItem({
  conversation,
  currentUser,
  active,
  onClick,
}: {
  conversation: Conversation
  currentUser: User
  active: boolean
  onClick: () => void
}) {
  const other = conversation.participants.find(
    (participant) => participant.user.id !== currentUser.id,
  )?.user
  return (
    <button
      onClick={onClick}
      className={`flex w-full gap-3 rounded-2xl p-3 text-left transition ${
        active ? 'bg-ink text-white' : 'hover:bg-black/5'
      }`}
    >
      <div className="relative grid h-11 w-11 shrink-0 place-items-center rounded-2xl bg-accent/15 font-black text-accent">
        {conversation.title.slice(0, 1).toUpperCase()}
        {conversation.type === 'DIRECT' && other && (
          <span className="absolute -bottom-0.5 -right-0.5">
            <OnlineStatus userId={other.id} />
          </span>
        )}
      </div>
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-2">
          <strong className="truncate text-sm">{conversation.title}</strong>
          {conversation.unreadCount > 0 && (
            <span className="ml-auto rounded-full bg-accent px-2 py-0.5 text-[10px] font-black text-white">
              {conversation.unreadCount}
            </span>
          )}
        </div>
        <p
          className={`mt-1 truncate text-xs ${
            active ? 'text-white/55' : 'text-black/45'
          }`}
        >
          {conversation.lastMessage?.content ?? 'No messages yet'}
        </p>
      </div>
    </button>
  )
}
