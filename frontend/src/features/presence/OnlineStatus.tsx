import { useQuery } from '@tanstack/react-query'
import { httpClient } from '../../shared/api/httpClient'
import type { ApiResponse } from '../../shared/api/types'
import { useRealtimeStore } from '../realtime/realtimeStore'

type Presence = { userId: number; online: boolean; lastSeenAt?: string }

export function OnlineStatus({ userId }: { userId: number }) {
  const realtime = useRealtimeStore((state) => state.presenceByUser[userId])
  const query = useQuery({
    queryKey: ['presence', userId],
    queryFn: async () => {
      const response = await httpClient.get<ApiResponse<Presence>>(
        `/users/${userId}/presence`,
      )
      return response.data.data
    },
    staleTime: 30_000,
  })
  const online = realtime?.online ?? query.data?.online ?? false
  return (
    <span
      className={`inline-block h-2.5 w-2.5 rounded-full ring-2 ring-white ${
        online ? 'bg-emerald-500' : 'bg-black/25'
      }`}
      title={online ? 'Online' : 'Offline'}
    />
  )
}
