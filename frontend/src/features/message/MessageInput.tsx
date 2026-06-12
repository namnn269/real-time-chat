import { useRef, useState, type ChangeEvent, type FormEvent } from 'react'
import { LoaderCircle, Paperclip, Send, X } from 'lucide-react'
import { Button } from '../../shared/components/Button'
import { uploadAttachment } from './api'
import type { Attachment } from './types'

export function MessageInput({
  disabled,
  onSend,
  onTyping,
}: {
  disabled: boolean
  onSend: (content: string, attachments: Attachment[]) => void
  onTyping: (typing: boolean) => void
}) {
  const [content, setContent] = useState('')
  const [attachments, setAttachments] = useState<Attachment[]>([])
  const [uploading, setUploading] = useState(false)
  const [uploadError, setUploadError] = useState('')
  const typingTimer = useRef<number | undefined>(undefined)
  const fileInput = useRef<HTMLInputElement>(null)

  function change(value: string) {
    setContent(value)
    onTyping(Boolean(value.trim()))
    window.clearTimeout(typingTimer.current)
    typingTimer.current = window.setTimeout(() => onTyping(false), 1_500)
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    const value = content.trim()
    if ((!value && attachments.length === 0) || disabled || uploading) return
    onSend(value, attachments)
    setContent('')
    setAttachments([])
    onTyping(false)
  }

  async function chooseFiles(event: ChangeEvent<HTMLInputElement>) {
    const files = [...(event.target.files ?? [])].slice(
      0,
      Math.max(0, 10 - attachments.length),
    )
    event.target.value = ''
    if (!files.length) return
    setUploading(true)
    setUploadError('')
    try {
      const uploaded = await Promise.all(files.map(uploadAttachment))
      setAttachments((current) => [...current, ...uploaded].slice(0, 10))
    } catch {
      setUploadError('Could not upload attachment.')
    } finally {
      setUploading(false)
    }
  }

  return (
    <form
      onSubmit={submit}
      className="border-t border-black/10 bg-white p-4"
    >
      {attachments.length > 0 && (
        <div className="mb-3 flex flex-wrap gap-2">
          {attachments.map((attachment) => (
            <div
              key={attachment.id}
              className="flex max-w-48 items-center gap-2 rounded-xl bg-black/5 px-3 py-2 text-xs"
            >
              <span className="truncate">{attachment.fileName}</span>
              <button
                type="button"
                aria-label={`Remove ${attachment.fileName}`}
                onClick={() =>
                  setAttachments((current) =>
                    current.filter((item) => item.id !== attachment.id),
                  )
                }
              >
                <X size={13} />
              </button>
            </div>
          ))}
        </div>
      )}
      {uploadError && (
        <p className="mb-2 text-xs font-semibold text-red-600">{uploadError}</p>
      )}
      <div className="flex gap-3">
        <input
          ref={fileInput}
          className="hidden"
          type="file"
          multiple
          onChange={chooseFiles}
          disabled={disabled || uploading || attachments.length >= 10}
        />
        <button
          type="button"
          className="grid h-12 w-12 shrink-0 place-items-center rounded-2xl bg-black/5 text-black/55 hover:bg-black/10"
          onClick={() => fileInput.current?.click()}
          disabled={disabled || uploading || attachments.length >= 10}
          aria-label="Attach files"
        >
          {uploading ? (
            <LoaderCircle className="animate-spin" size={18} />
          ) : (
            <Paperclip size={18} />
          )}
        </button>
        <input
          className="min-w-0 flex-1 rounded-2xl bg-black/5 px-4 py-3 text-sm outline-none focus:ring-2 focus:ring-teal/25"
          placeholder={
            disabled ? 'Waiting for connection...' : 'Write a message'
          }
          value={content}
          onChange={(event) => change(event.target.value)}
          disabled={disabled}
          maxLength={5_000}
        />
        <Button
          aria-label="Send message"
          className="grid h-12 w-12 place-items-center rounded-2xl p-0"
          disabled={
            disabled ||
            uploading ||
            (!content.trim() && attachments.length === 0)
          }
        >
          <Send size={18} />
        </Button>
      </div>
    </form>
  )
}
