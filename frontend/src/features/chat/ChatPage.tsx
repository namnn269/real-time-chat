import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import {
  Bell,
  BellOff,
  LogOut,
  MessageSquarePlus,
  MonitorSmartphone,
  Users,
  X,
} from 'lucide-react'
import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { Button } from '../../shared/components/Button'
import { ErrorState } from '../../shared/components/ErrorState'
import { Input } from '../../shared/components/Input'
import { Loading } from '../../shared/components/Loading'
import { useAuthStore } from '../auth/store'
import {
  getDeviceSessions,
  logout as logoutApi,
  revokeDeviceSession,
} from '../auth/api'
import {
  createDirectConversation,
  createGroupConversation,
  getConversations,
  markRead,
} from '../conversation/api'
import { ConversationList } from '../conversation/ConversationList'
import type { Conversation } from '../conversation/types'
import {
  deleteMessage,
  editMessage,
  getMessages,
  toggleReaction,
} from '../message/api'
import { MessageInput } from '../message/MessageInput'
import { MessageList } from '../message/MessageList'
import type { ChatMessage } from '../message/types'
import { useChatSocket } from '../realtime/useChatSocket'
import { mergeIntoMessageCache } from '../realtime/eventHandlers'
import { useRealtimeStore } from '../realtime/realtimeStore'
import { OnlineStatus } from '../presence/OnlineStatus'
import { usePushNotifications } from '../push/usePushNotifications'

export function ChatPage() {
  const { conversationId: conversationIdParam } = useParams()
  const conversationId = conversationIdParam
    ? Number(conversationIdParam)
    : undefined
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const user = useAuthStore((state) => state.user)
  const clearAuth = useAuthStore((state) => state.clear)
  const refreshToken = useAuthStore((state) => state.refreshToken)
  const sessionId = useAuthStore((state) => state.sessionId)
  const connectionStatus = useRealtimeStore(
    (state) => state.connectionStatus,
  )
  const setActiveConversation = useRealtimeStore(
    (state) => state.setActiveConversation,
  )
  const realtimeError = useRealtimeStore((state) => state.error)
  const [dialog, setDialog] = useState<'direct' | 'group' | null>(null)
  const [showDevices, setShowDevices] = useState(false)
  const { sendMessage, sendTyping, sendRead } = useChatSocket()
  const push = usePushNotifications()

  const editMutation = useMutation({
    mutationFn: ({
      message,
      content,
    }: {
      message: ChatMessage
      content: string
    }) => editMessage(message.conversationId, message.messageId!, content),
    onSuccess: (message) => mergeIntoMessageCache(queryClient, message),
  })
  const deleteMutation = useMutation({
    mutationFn: (message: ChatMessage) =>
      deleteMessage(message.conversationId, message.messageId!),
    onSuccess: (message) => mergeIntoMessageCache(queryClient, message),
  })
  const reactionMutation = useMutation({
    mutationFn: ({
      message,
      reaction,
    }: {
      message: ChatMessage
      reaction: string
    }) => toggleReaction(message.conversationId, message.messageId!, reaction),
    onSuccess: (message) => mergeIntoMessageCache(queryClient, message),
  })

  const conversationsQuery = useQuery({
    queryKey: ['conversations'],
    queryFn: getConversations,
  })
  const conversation = conversationsQuery.data?.find(
    (item) => item.id === conversationId,
  )

  const messagesQuery = useInfiniteQuery({
    queryKey: ['messages', conversationId],
    enabled: conversationId != null,
    initialPageParam: undefined as number | undefined,
    queryFn: ({ pageParam }) =>
      getMessages(conversationId!, {
        beforeMessageId: pageParam,
        limit: 30,
      }),
    getNextPageParam: (lastPage) =>
      lastPage.hasMore ? lastPage.items[0]?.messageId : undefined,
  })

  const messages = useMemo(
    () =>
      [...(messagesQuery.data?.pages ?? [])]
        .reverse()
        .flatMap((page) => page.items),
    [messagesQuery.data],
  )
  const newestMessageId = messages.at(-1)?.messageId

  useEffect(() => {
    setActiveConversation(conversationId ?? null)
    return () => setActiveConversation(null)
  }, [conversationId, setActiveConversation])

  useEffect(() => {
    if (conversationId && newestMessageId) {
      void markRead(conversationId, newestMessageId)
      sendRead(conversationId, newestMessageId)
      queryClient.setQueryData(
        ['conversations'],
        conversationsQuery.data?.map((item) =>
          item.id === conversationId ? { ...item, unreadCount: 0 } : item,
        ),
      )
    }
  }, [
    conversationId,
    conversationsQuery.data,
    newestMessageId,
    queryClient,
    sendRead,
  ])

  if (!user) return <NavigateToLogin />

  async function logout() {
    if (refreshToken) {
      try {
        await logoutApi(refreshToken)
      } catch {
        // Local logout still completes when the backend is unavailable.
      }
    }
    clearAuth()
    useRealtimeStore.getState().clear()
    queryClient.clear()
    navigate('/login')
  }

  function retry(message: ChatMessage) {
    if (
      message.clientMessageId &&
      (message.content || message.attachments?.length)
    ) {
      sendMessage(
        message.conversationId,
        message.content ?? '',
        message.clientMessageId,
        message.attachments,
      )
    }
  }

  return (
    <main className="h-screen bg-canvas p-0 md:p-4">
      <div className="mx-auto flex h-full max-w-[1500px] overflow-hidden bg-white shadow-2xl shadow-black/10 md:rounded-[2rem] md:border md:border-black/10">
        <aside
          className={`w-full shrink-0 border-r border-black/10 bg-white md:w-80 ${
            conversationId ? 'hidden md:flex' : 'flex'
          } flex-col`}
        >
          <div className="border-b border-black/10 p-5">
            <div className="flex items-center justify-between">
              <div>
                <div className="text-xs font-black uppercase tracking-[0.25em] text-accent">
                  Relay
                </div>
                <h1 className="mt-1 text-xl font-black">Conversations</h1>
              </div>
              <button
                className="rounded-xl p-2 text-black/45 hover:bg-black/5 hover:text-black"
                onClick={() => void logout()}
                aria-label="Log out"
              >
                <LogOut size={18} />
              </button>
            </div>
            {push.supported && push.enabled && (
              <button
                className="mt-3 flex w-full items-center justify-center gap-2 rounded-xl bg-black/5 px-3 py-2 text-xs font-bold text-black/55 hover:bg-black/10"
                disabled={push.loading}
                onClick={() =>
                  void (push.subscribed ? push.disable() : push.enable())
                }
              >
                {push.subscribed ? <BellOff size={14} /> : <Bell size={14} />}
                {push.subscribed
                  ? 'Disable notifications'
                  : 'Enable notifications'}
              </button>
            )}
            <button
              className="mt-2 flex w-full items-center justify-center gap-2 rounded-xl bg-black/5 px-3 py-2 text-xs font-bold text-black/55 hover:bg-black/10"
              onClick={() => setShowDevices(true)}
            >
              <MonitorSmartphone size={14} /> Manage devices
            </button>
            <div className="mt-4 grid grid-cols-2 gap-2">
              <Button
                className="flex items-center justify-center gap-2 bg-teal text-xs"
                onClick={() => setDialog('direct')}
              >
                <MessageSquarePlus size={15} /> Direct
              </Button>
              <Button
                className="flex items-center justify-center gap-2 bg-black/10 text-xs text-ink hover:bg-black/15"
                onClick={() => setDialog('group')}
              >
                <Users size={15} /> Group
              </Button>
            </div>
          </div>
          <div className="flex-1 overflow-y-auto p-3">
            {conversationsQuery.isLoading && <Loading />}
            {conversationsQuery.isError && (
              <ErrorState message="Could not load conversations." />
            )}
            {conversationsQuery.data && (
              <ConversationList
                conversations={conversationsQuery.data}
                currentUser={user}
                activeId={conversationId}
                onSelect={(id) => navigate(`/chat/${id}`)}
              />
            )}
          </div>
          <div className="border-t border-black/10 p-4 text-xs text-black/45">
            Signed in as <strong>{user.displayName}</strong>
          </div>
        </aside>

        <section
          className={`min-w-0 flex-1 ${conversationId ? 'flex' : 'hidden md:flex'} flex-col`}
        >
          <ConnectionBanner status={connectionStatus} error={realtimeError} />
          {conversation ? (
            <>
              <header className="flex h-[76px] items-center gap-3 border-b border-black/10 px-5">
                <button
                  className="text-sm font-bold text-teal md:hidden"
                  onClick={() => navigate('/chat')}
                >
                  Back
                </button>
                <div className="grid h-11 w-11 place-items-center rounded-2xl bg-accent/15 font-black text-accent">
                  {conversation.title.slice(0, 1).toUpperCase()}
                </div>
                <div>
                  <h2 className="font-black">{conversation.title}</h2>
                  <ConversationPresence
                    conversation={conversation}
                    currentUserId={user.id}
                  />
                </div>
              </header>
              {messagesQuery.isLoading ? (
                <Loading label="Loading messages" />
              ) : messagesQuery.isError ? (
                <ErrorState message="Could not load message history." />
              ) : (
                <MessageList
                  messages={messages}
                  currentUserId={user.id}
                  hasMore={Boolean(messagesQuery.hasNextPage)}
                  loadingMore={messagesQuery.isFetchingNextPage}
                  loadMore={() => void messagesQuery.fetchNextPage()}
                  retry={retry}
                  edit={(message, content) =>
                    editMutation.mutate({ message, content })
                  }
                  remove={(message) => {
                    if (window.confirm('Delete this message?')) {
                      deleteMutation.mutate(message)
                    }
                  }}
                  react={(message, reaction) =>
                    reactionMutation.mutate({ message, reaction })
                  }
                />
              )}
              <TypingIndicator conversationId={conversation.id} />
              <MessageInput
                disabled={connectionStatus !== 'CONNECTED'}
                onSend={(content, attachments) =>
                  sendMessage(
                    conversation.id,
                    content,
                    undefined,
                    attachments,
                  )
                }
                onTyping={(typing) =>
                  sendTyping(conversation.id, typing)
                }
              />
            </>
          ) : (
            <div className="grid flex-1 place-items-center bg-canvas p-8 text-center">
              <div>
                <div className="mx-auto grid h-20 w-20 place-items-center rounded-[2rem] bg-ink text-3xl text-white">
                  R
                </div>
                <h2 className="mt-5 text-2xl font-black">
                  Choose a conversation
                </h2>
                <p className="mt-2 text-sm text-black/45">
                  Messages stay in MySQL and catch up after reconnect.
                </p>
              </div>
            </div>
          )}
        </section>
      </div>
      {dialog && (
        <NewConversationDialog
          type={dialog}
          close={() => setDialog(null)}
          onCreated={(id) => {
            setDialog(null)
            void queryClient.invalidateQueries({ queryKey: ['conversations'] })
            navigate(`/chat/${id}`)
          }}
        />
      )}
      {showDevices && (
        <DeviceSessionsDialog
          currentSessionId={sessionId}
          close={() => setShowDevices(false)}
        />
      )}
    </main>
  )
}

function ConnectionBanner({
  status,
  error,
}: {
  status: string
  error: string | null
}) {
  if (status === 'CONNECTED' && !error) return null
  return (
    <div
      className={`px-4 py-2 text-center text-xs font-bold ${
        status === 'FAILED'
          ? 'bg-red-100 text-red-700'
          : 'bg-amber-100 text-amber-800'
      }`}
    >
      {error ?? status.toLowerCase()}
    </div>
  )
}

function ConversationPresence({
  conversation,
  currentUserId,
}: {
  conversation: Conversation
  currentUserId: number
}) {
  const other = conversation.participants.find(
    (participant) => participant.user.id !== currentUserId,
  )
  if (conversation.type !== 'DIRECT' || !other) {
    return (
      <p className="text-xs text-black/40">
        {conversation.participants.length} participants
      </p>
    )
  }
  return (
    <p className="flex items-center gap-1.5 text-xs text-black/40">
      <OnlineStatus userId={other.user.id} /> presence
    </p>
  )
}

function TypingIndicator({ conversationId }: { conversationId: number }) {
  const typing = useRealtimeStore(
    (state) => state.typingByConversation[conversationId],
  )
  const [now, setNow] = useState(Date.now())
  useEffect(() => {
    const interval = window.setInterval(() => setNow(Date.now()), 1_000)
    return () => window.clearInterval(interval)
  }, [])
  const count = Object.values(typing ?? {}).filter((expiry) => expiry > now).length
  return (
    <div className="h-6 bg-canvas px-5 text-xs text-black/40">
      {count > 0 ? `${count} participant${count > 1 ? 's are' : ' is'} typing...` : ''}
    </div>
  )
}

function NewConversationDialog({
  type,
  close,
  onCreated,
}: {
  type: 'direct' | 'group'
  close: () => void
  onCreated: (id: number) => void
}) {
  const [username, setUsername] = useState('')
  const [title, setTitle] = useState('')
  const [error, setError] = useState('')
  const mutation = useMutation({
    mutationFn: () =>
      type === 'direct'
        ? createDirectConversation(username.trim())
        : createGroupConversation(
            title.trim(),
            username
              .split(',')
              .map((value) => value.trim())
              .filter(Boolean),
          ),
    onSuccess: (conversation) => onCreated(conversation.id),
    onError: () => setError('Could not create conversation. Check usernames.'),
  })

  function submit(event: FormEvent) {
    event.preventDefault()
    setError('')
    mutation.mutate()
  }

  return (
    <div className="fixed inset-0 z-20 grid place-items-center bg-ink/45 p-4">
      <form
        onSubmit={submit}
        className="w-full max-w-md rounded-[2rem] bg-white p-7 shadow-2xl"
      >
        <h2 className="text-2xl font-black">
          New {type === 'direct' ? 'direct chat' : 'group'}
        </h2>
        <div className="mt-5 space-y-3">
          {type === 'group' && (
            <Input
              placeholder="Group title"
              value={title}
              onChange={(event) => setTitle(event.target.value)}
              required
            />
          )}
          <Input
            placeholder={
              type === 'direct'
                ? 'Username'
                : 'Usernames separated by commas'
            }
            value={username}
            onChange={(event) => setUsername(event.target.value)}
            required
          />
          {error && <p className="text-sm text-red-600">{error}</p>}
        </div>
        <div className="mt-6 flex justify-end gap-2">
          <Button
            type="button"
            className="bg-black/10 text-ink hover:bg-black/15"
            onClick={close}
          >
            Cancel
          </Button>
          <Button disabled={mutation.isPending}>
            {mutation.isPending ? 'Creating...' : 'Create'}
          </Button>
        </div>
      </form>
    </div>
  )
}

function NavigateToLogin() {
  const navigate = useNavigate()
  useEffect(() => {
    void navigate('/login')
  }, [navigate])
  return null
}

function DeviceSessionsDialog({
  currentSessionId,
  close,
}: {
  currentSessionId: number | null
  close: () => void
}) {
  const queryClient = useQueryClient()
  const sessions = useQuery({
    queryKey: ['device-sessions'],
    queryFn: getDeviceSessions,
  })
  const revoke = useMutation({
    mutationFn: revokeDeviceSession,
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: ['device-sessions'] }),
  })

  return (
    <div className="fixed inset-0 z-30 grid place-items-center bg-ink/45 p-4">
      <section className="w-full max-w-lg rounded-[2rem] bg-white p-7 shadow-2xl">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-2xl font-black">Device sessions</h2>
            <p className="mt-1 text-sm text-black/45">
              Revoke browsers you no longer use.
            </p>
          </div>
          <button aria-label="Close device sessions" onClick={close}>
            <X size={20} />
          </button>
        </div>
        <div className="mt-5 max-h-96 space-y-3 overflow-y-auto">
          {sessions.isLoading && <Loading label="Loading devices" />}
          {sessions.data?.map((session) => (
            <div
              key={session.id}
              className="flex items-center justify-between gap-4 rounded-2xl border border-black/10 p-4"
            >
              <div className="min-w-0">
                <p className="truncate font-bold">
                  {session.deviceName}
                  {session.id === currentSessionId ? ' (this device)' : ''}
                </p>
                <p className="mt-1 text-xs text-black/40">
                  {session.ipAddress ?? 'Unknown IP'} ·{' '}
                  {session.active ? 'Active' : 'Expired or revoked'}
                </p>
              </div>
              {session.active && session.id !== currentSessionId && (
                <Button
                  className="shrink-0 bg-red-100 px-3 py-2 text-xs text-red-700 hover:bg-red-200"
                  disabled={revoke.isPending}
                  onClick={() => revoke.mutate(session.id)}
                >
                  Revoke
                </Button>
              )}
            </div>
          ))}
        </div>
      </section>
    </div>
  )
}
