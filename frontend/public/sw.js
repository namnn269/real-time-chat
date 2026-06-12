self.addEventListener('push', (event) => {
  const payload = event.data
    ? event.data.json()
    : { title: 'Relay', body: 'You have a new message', url: '/chat' }
  event.waitUntil(
    self.registration.showNotification(payload.title || 'Relay', {
      body: payload.body,
      tag: payload.tag,
      data: { url: payload.url || '/chat' },
    }),
  )
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = event.notification.data?.url || '/chat'
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(
      (clients) => {
        const existing = clients.find((client) => 'focus' in client)
        if (existing) {
          existing.navigate(url)
          return existing.focus()
        }
        return self.clients.openWindow(url)
      },
    ),
  )
})
