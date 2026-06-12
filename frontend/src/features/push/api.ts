import { httpClient } from '../../shared/api/httpClient'
import type { ApiResponse } from '../../shared/api/types'

export type PushConfiguration = {
  enabled: boolean
  publicKey: string
}

export async function getPushConfiguration() {
  const response =
    await httpClient.get<ApiResponse<PushConfiguration>>('/push/config')
  return response.data.data
}

export async function savePushSubscription(subscription: PushSubscription) {
  const json = subscription.toJSON()
  await httpClient.post('/push/subscriptions', {
    endpoint: json.endpoint,
    keys: json.keys,
  })
}

export async function deletePushSubscription(endpoint: string) {
  await httpClient.delete('/push/subscriptions', {
    data: { endpoint },
  })
}
