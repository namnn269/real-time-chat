# Architecture

Relay is a stateless Spring Boot service behind Nginx. Any HTTP request or
WebSocket connection can reach either backend instance.

## Durable state

MySQL stores users, device sessions, conversations, participants, messages,
attachments, reactions, receipts, push subscriptions and outbox events. A
message transaction writes the message, claims uploaded attachments, updates
the conversation and unread counters, creates receipts, and writes realtime and
notification outbox events atomically.

The outbox publisher claims `NEW` rows with `FOR UPDATE SKIP LOCKED`, publishes
them to Redis and marks them `PUBLISHED`. Delivery is at-least-once, so clients
deduplicate by `eventId`, `messageId` and `clientMessageId`.

## Realtime bridge

Redis Pub/Sub carries transient fan-out notifications. Every backend subscribes
to `chat:events`; an instance forwards an event only when the target user has a
local STOMP session. Redis is never used as message history.

Presence uses `presence:user:{id}` with a 60-second TTL. Local sessions refresh
the key every 20 seconds. Redis expiration events produce offline updates, which
avoids reporting a user offline while another backend still owns a session.

## Reconnect

After reconnect the browser refetches conversations and requests active
conversation messages with `afterMessageId=<newest local id>`. Missed Pub/Sub
events are therefore recovered from MySQL.

## Device sessions

Access JWTs are short-lived and remain stateless. Refresh tokens are opaque
random values; only SHA-256 hashes are stored in `auth_sessions`. Every refresh
locks and revokes the current session row, creates a replacement row, and
returns a new refresh token. Users can inspect and revoke individual devices.

## Attachments

Attachment bytes are stored in S3-compatible object storage. The local Compose
stack uses MinIO. MySQL stores metadata and ownership. Uploads remain `READY`
until a message transaction locks and changes them to `ATTACHED`, preventing a
single upload from being claimed concurrently by multiple messages.

Message responses contain short-lived presigned object URLs. Deleted messages
retain storage metadata for retention/audit purposes but no longer expose
attachments through the message DTO.

## Offline notifications

When push is enabled, a message transaction also writes one notification
outbox row per recipient. The publisher uses `FOR UPDATE SKIP LOCKED`, skips
users currently online in Redis, and sends Web Push to registered endpoints.
Expired subscriptions are removed after provider responses `404` or `410`.
Temporary failures use exponential backoff and become `FAILED` after eight
attempts.
