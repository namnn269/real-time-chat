import { Check, Pencil, RotateCcw, Trash2, X } from 'lucide-react'
import { useState } from 'react'
import type { ChatMessage } from './types'

const reactionLabels = {
  LIKE: 'Like',
  LOVE: 'Love',
  LAUGH: 'Laugh',
  WOW: 'Wow',
  SAD: 'Sad',
  CLAP: 'Clap',
} as const

export function MessageBubble({
  message,
  mine,
  onRetry,
  onEdit,
  onDelete,
  onReact,
}: {
  message: ChatMessage
  mine: boolean
  onRetry: (message: ChatMessage) => void
  onEdit: (message: ChatMessage, content: string) => void
  onDelete: (message: ChatMessage) => void
  onReact: (message: ChatMessage, reaction: string) => void
}) {
  const [editing, setEditing] = useState(false)
  const [content, setContent] = useState(message.content ?? '')
  const deleted = message.status === 'DELETED'

  return (
    <div className={`flex ${mine ? 'justify-end' : 'justify-start'}`}>
      <div className={`group max-w-[78%] ${mine ? 'items-end' : 'items-start'}`}>
        {!mine && (
          <p className="mb-1 px-1 text-[11px] font-bold text-black/45">
            {message.sender?.displayName ?? `User ${message.senderId}`}
          </p>
        )}
        <div
          className={`rounded-2xl px-4 py-2.5 text-sm shadow-sm ${
            mine
              ? 'rounded-br-md bg-ink text-white'
              : 'rounded-bl-md border border-black/5 bg-white'
          }`}
        >
          {editing ? (
            <div className="flex min-w-64 items-center gap-2">
              <input
                className="min-w-0 flex-1 rounded-lg bg-white/15 px-2 py-1 outline-none"
                value={content}
                maxLength={5_000}
                onChange={(event) => setContent(event.target.value)}
                autoFocus
              />
              <button
                aria-label="Save message"
                onClick={() => {
                  const value = content.trim()
                  if (value) onEdit(message, value)
                  setEditing(false)
                }}
              >
                <Check size={14} />
              </button>
              <button aria-label="Cancel edit" onClick={() => setEditing(false)}>
                <X size={14} />
              </button>
            </div>
          ) : deleted ? (
            <span className="italic opacity-60">Message deleted</span>
          ) : (
            <>
              {message.content && <p className="whitespace-pre-wrap">{message.content}</p>}
              {message.attachments?.map((attachment) =>
                attachment.type === 'IMAGE' ? (
                  <a
                    key={attachment.id}
                    href={attachment.url}
                    target="_blank"
                    rel="noreferrer"
                    className="mt-2 block"
                  >
                    <img
                      src={attachment.url}
                      alt={attachment.fileName}
                      className="max-h-72 rounded-xl object-cover"
                    />
                  </a>
                ) : (
                  <a
                    key={attachment.id}
                    href={attachment.url}
                    target="_blank"
                    rel="noreferrer"
                    className="mt-2 block rounded-xl bg-black/10 px-3 py-2 font-semibold underline"
                  >
                    {attachment.fileName}
                  </a>
                ),
              )}
            </>
          )}
        </div>
        {!deleted && message.messageId != null && (
          <div className="mt-1 flex flex-wrap gap-1 px-1">
            {Object.entries(reactionLabels).map(([reaction, label]) => {
              const summary = message.reactions?.find(
                (item) => item.reaction === reaction,
              )
              return (
                <button
                  key={reaction}
                  title={label}
                  className={`rounded-full border px-2 py-0.5 text-[10px] font-semibold ${
                    summary?.reactedByMe
                      ? 'border-teal bg-teal/10 text-teal'
                      : 'border-black/10 bg-white text-black/45'
                  }`}
                  onClick={() => onReact(message, reaction)}
                >
                  {label}
                  {summary ? ` ${summary.count}` : ''}
                </button>
              )
            })}
          </div>
        )}
        <div className="mt-1 flex items-center gap-2 px-1 text-[10px] text-black/40">
          <span>
            {new Date(message.createdAt).toLocaleTimeString([], {
              hour: '2-digit',
              minute: '2-digit',
            })}
          </span>
          {mine && <span>{message.deliveryStatus?.toLowerCase()}</span>}
          {message.editedAt && !deleted && <span>edited</span>}
          {mine && message.messageId != null && !deleted && (
            <>
              {message.messageType === 'TEXT' && (
                <button
                  className="opacity-0 transition group-hover:opacity-100"
                  aria-label="Edit message"
                  onClick={() => {
                    setContent(message.content ?? '')
                    setEditing(true)
                  }}
                >
                  <Pencil size={11} />
                </button>
              )}
              <button
                className="text-red-500 opacity-0 transition group-hover:opacity-100"
                aria-label="Delete message"
                onClick={() => onDelete(message)}
              >
                <Trash2 size={11} />
              </button>
            </>
          )}
          {message.deliveryStatus === 'FAILED' && (
            <button
              className="flex items-center gap-1 font-bold text-red-600"
              onClick={() => onRetry(message)}
            >
              <RotateCcw size={11} /> Retry
            </button>
          )}
        </div>
      </div>
    </div>
  )
}
