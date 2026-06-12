# REST API

All successful responses use `{ "data": ..., "meta": ... }`. Protected routes
require `Authorization: Bearer <token>`.

## Authentication

- `POST /api/auth/register` and `POST /api/auth/login`
  - Body:

    ```json
    {
      "username": "alice",
      "password": "secret12",
      "deviceName": "Chrome on macOS"
    }
    ```

  - Returns an access token, rotating refresh token, expiry, session ID and user.
- `POST /api/auth/refresh`
  - Body: `{ "refreshToken": "...", "deviceName": "Chrome on macOS" }`
  - The supplied token is revoked and replaced. Reusing it returns
    `INVALID_REFRESH_TOKEN`.
- `POST /api/auth/logout`
  - Body: `{ "refreshToken": "..." }`
- `GET /api/auth/sessions`
- `DELETE /api/auth/sessions/{sessionId}`
- `GET /api/me`

## Conversations

- `GET /api/conversations`
- `POST /api/conversations/direct`
  - Body: `{ "username": "bob" }`
- `POST /api/conversations/group`
  - Body: `{ "title": "Team", "usernames": ["bob", "carol"] }`
- `GET /api/conversations/{id}`
- `POST /api/conversations/{id}/participants`
  - Body: `{ "usernames": ["dave"] }`
- `DELETE /api/conversations/{id}/participants/{userId}`
- `PATCH /api/conversations/{id}/participants/{userId}/role`
  - Body: `{ "role": "ADMIN" }`

Creating the same direct conversation returns the existing conversation.
Only group owners/admins manage participants; only the owner changes roles.

## Messages and presence

- `GET /api/conversations/{id}/messages?limit=30`
- Older: `?beforeMessageId=100&limit=30`
- Reconnect: `?afterMessageId=100&limit=100`
- `POST /api/conversations/{id}/read`
  - Body: `{ "lastReadMessageId": 100 }`
- `PATCH /api/conversations/{id}/messages/{messageId}`
  - Body: `{ "content": "edited text" }`
- `DELETE /api/conversations/{id}/messages/{messageId}`
- `PUT /api/conversations/{id}/messages/{messageId}/reactions`
  - Body: `{ "reaction": "LIKE" }`
  - Supported reactions: `LIKE`, `LOVE`, `LAUGH`, `WOW`, `SAD`, `CLAP`.
- `POST /api/attachments`
  - Multipart field: `file`
  - Returns attachment metadata and a short-lived download URL.
- `GET /api/push/config`
- `POST /api/push/subscriptions`

  ```json
  {
    "endpoint": "https://push-service.example/...",
    "keys": {
      "p256dh": "...",
      "auth": "..."
    }
  }
  ```

- `DELETE /api/push/subscriptions`
  - Body: `{ "endpoint": "https://push-service.example/..." }`
- `GET /api/users/{userId}/presence`

`beforeMessageId` and `afterMessageId` cannot be combined. Limits are capped at
100. Message lists are returned in ascending message ID order. Only the sender
may edit or delete a message. Reactions require active conversation membership.

## Attachments

Upload attachments before sending the STOMP message, then include returned IDs:

```json
{
  "clientMessageId": "client-uuid",
  "messageType": "IMAGE",
  "content": "",
  "replyToMessageId": null,
  "attachmentIds": [12]
}
```

`IMAGE` accepts only image uploads. `FILE` accepts image or file uploads.
Uploads are limited to ten attachments per message and the configured size
limit, 10 MB by default.
