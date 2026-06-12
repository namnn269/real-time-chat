# Realtime Contract

Connect a native STOMP client to `/ws`. SockJS is not enabled. Authenticate the
STOMP `CONNECT` frame with either header:

```text
Authorization: Bearer <jwt>
access_token: <jwt>
```

The authenticated STOMP principal is the numeric user ID from the JWT subject.
Any application frame without an authenticated principal is rejected.

## Destinations

Send:

- `/app/conversations/{conversationId}/messages`
- `/app/conversations/{conversationId}/typing`
- `/app/conversations/{conversationId}/read`

Subscribe:

- `/user/queue/messages`
- `/user/queue/conversations`
- `/user/queue/presence`
- `/user/queue/errors`

## Client Payloads

Send message:

```json
{
  "clientMessageId": "0e6ef996-e8f2-4d27-8ea6-334e97323adc",
  "content": "hello",
  "messageType": "TEXT",
  "replyToMessageId": null,
  "attachmentIds": []
}
```

`clientMessageId` is scoped to the sender and is reused when retrying. Content
is limited to 5,000 characters. Phase 3 accepts `TEXT`, `IMAGE`, and `FILE`;
attachments are uploaded over REST before publishing the STOMP frame.

Typing:

```json
{
  "typing": true
}
```

Mark read:

```json
{
  "lastReadMessageId": 123
}
```

## Server Envelope

Every pushed event uses an UTC `Instant`:

```json
{
  "eventId": "server-uuid",
  "eventType": "MESSAGE_CREATED",
  "occurredAt": "2026-06-12T00:00:00Z",
  "data": {}
}
```

`MESSAGE_CREATED`, `MESSAGE_UPDATED`, `MESSAGE_DELETED`, `TYPING`, and
`READ_RECEIPT` are delivered to `/user/queue/messages`.
`CONVERSATION_UPDATED` is delivered to `/user/queue/conversations`, and
`PRESENCE_CHANGED` to `/user/queue/presence`.

Example `MESSAGE_CREATED` data:

```json
{
  "messageId": 124,
  "clientMessageId": "0e6ef996-e8f2-4d27-8ea6-334e97323adc",
  "conversationId": 42,
  "senderId": 7,
  "sender": {
    "id": 7,
    "username": "alice",
    "displayName": "Alice"
  },
  "messageType": "TEXT",
  "content": "hello",
  "status": "SENT",
  "deliveryStatus": "SENT",
  "replyToMessageId": null,
  "attachments": [],
  "reactions": [],
  "createdAt": "2026-06-12T00:00:00Z",
  "updatedAt": "2026-06-12T00:00:00Z",
  "editedAt": null,
  "deletedAt": null
}
```

Message edits and reaction changes use `MESSAGE_UPDATED`. Soft deletion uses
`MESSAGE_DELETED`. Both carry the complete current message DTO and are durable
outbox events delivered to `/user/queue/messages`.

## Errors

Application errors are sent to `/user/queue/errors`; raw exception details and
stack traces are never exposed:

```json
{
  "eventId": "server-uuid",
  "eventType": "ERROR",
  "occurredAt": "2026-06-12T00:00:00Z",
  "data": {
    "code": "INVALID_MESSAGE",
    "message": "Message content is required",
    "conversationId": 42,
    "clientMessageId": "0e6ef996-e8f2-4d27-8ea6-334e97323adc"
  }
}
```

Error codes are `INVALID_MESSAGE`, `CONVERSATION_NOT_FOUND`,
`CONVERSATION_ACCESS_DENIED`, `RATE_LIMITED`, `UNAUTHORIZED`, and
`INTERNAL_ERROR`. Redis failure in the fixed-window rate limiter fails closed
and returns a temporary `INTERNAL_ERROR`.

## Delivery Model

Messages, conversation updates, and read receipts are committed with an outbox
row and later published to Redis channel `chat:events`. Delivery is at least
once, so clients deduplicate using `eventId` and `messageId`.

Typing is transient and publishes directly to Redis. Retrying the same
`clientMessageId` returns the existing message and emits a sender-only
acknowledgement without incrementing unread counts or inserting a new message.
