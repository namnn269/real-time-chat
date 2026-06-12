import { useCallback, useEffect, useState } from 'react'
import {
  deletePushSubscription,
  getPushConfiguration,
  savePushSubscription,
  type PushConfiguration,
} from './api'

export function usePushNotifications() {
  const supported =
    'serviceWorker' in navigator &&
    'PushManager' in window &&
    'Notification' in window
  const [configuration, setConfiguration] =
    useState<PushConfiguration | null>(null)
  const [subscribed, setSubscribed] = useState(false)
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (!supported) return
    void getPushConfiguration()
      .then(setConfiguration)
      .catch(() => setConfiguration({ enabled: false, publicKey: '' }))
    void navigator.serviceWorker
      .register('/sw.js')
      .then((registration) => registration.pushManager.getSubscription())
      .then((subscription) => setSubscribed(Boolean(subscription)))
      .catch(() => setSubscribed(false))
  }, [supported])

  const enable = useCallback(async () => {
    if (!supported || !configuration?.enabled) return
    setLoading(true)
    try {
      const permission = await Notification.requestPermission()
      if (permission !== 'granted') return
      const registration = await navigator.serviceWorker.ready
      const existing = await registration.pushManager.getSubscription()
      const subscription =
        existing ??
        (await registration.pushManager.subscribe({
          userVisibleOnly: true,
          applicationServerKey: base64UrlToBytes(configuration.publicKey),
        }))
      await savePushSubscription(subscription)
      setSubscribed(true)
    } finally {
      setLoading(false)
    }
  }, [configuration, supported])

  const disable = useCallback(async () => {
    if (!supported) return
    setLoading(true)
    try {
      const registration = await navigator.serviceWorker.ready
      const subscription = await registration.pushManager.getSubscription()
      if (subscription) {
        await deletePushSubscription(subscription.endpoint)
        await subscription.unsubscribe()
      }
      setSubscribed(false)
    } finally {
      setLoading(false)
    }
  }, [supported])

  return {
    supported,
    enabled: Boolean(configuration?.enabled),
    subscribed,
    loading,
    enable,
    disable,
  }
}

function base64UrlToBytes(value: string) {
  const padding = '='.repeat((4 - (value.length % 4)) % 4)
  const base64 = (value + padding).replace(/-/g, '+').replace(/_/g, '/')
  const raw = window.atob(base64)
  return Uint8Array.from([...raw].map((character) => character.charCodeAt(0)))
}
