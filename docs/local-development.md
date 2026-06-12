# Local Development

## Full stack

```bash
cp .env.example .env
docker compose up --build
```

Open `http://localhost:8088`. Nginx load-balances REST and WebSocket connections
between `backend-1` and `backend-2`. The backends are also exposed directly at
`http://localhost:8081` and `http://localhost:8082` for multi-instance checks.
MinIO API is available at `http://localhost:9000` and its console at
`http://localhost:9001`.

## Run applications locally

Start infrastructure only:

```bash
docker compose up -d mysql redis minio
./mvnw spring-boot:run
cd frontend && npm install && npm run dev
```

Run checks:

```bash
./mvnw test
./mvnw package
docker compose config --quiet
cd frontend
npm test
npm run lint
npm run build
```

## Multi-instance check

1. Start `docker compose up --build` and wait until all health checks pass.
2. Register two users in separate browser profiles at `http://localhost:8088`.
3. Create a direct conversation and keep both profiles connected.
4. Confirm both instances subscribed to Redis:

   ```bash
   docker compose logs backend-1 backend-2
   ```

5. For deterministic routing, connect one STOMP client to
   `ws://localhost:8081/ws` and the other to `ws://localhost:8082/ws`. Put its
   JWT in either the `Authorization` or `access_token` CONNECT header.
6. Subscribe both clients to `/user/queue/messages`,
   `/user/queue/conversations`, `/user/queue/presence`, and
   `/user/queue/errors`.
7. Send a message through backend 1. The recipient connected to backend 2 must
   receive one `MESSAGE_CREATED` event, and both users must receive the
   conversation update.
8. Resend the same payload with the same `clientMessageId`. Only the sender
   receives the acknowledgement; refreshing history still shows one database
   message.
9. Send typing and read payloads in both directions and verify the other
   instance receives them through Redis.
10. Stop one backend with `docker compose stop backend-1`; reconnect through
    `http://localhost:8088` and verify REST history fills missed events.

The direct backend ports are intended for local verification only. Normal
browser traffic should use Nginx on port `8088`; sticky sessions are not
required.

## Web Push

Push is disabled by default. Generate a VAPID key pair:

```bash
npx web-push generate-vapid-keys
```

Set these values in `.env`, then rebuild the backend and frontend:

```dotenv
PUSH_ENABLED=true
VAPID_PUBLIC_KEY=<generated-public-key>
VAPID_PRIVATE_KEY=<generated-private-key>
VAPID_SUBJECT=mailto:admin@example.com
```

The browser must run on HTTPS or localhost. Sign in, select **Enable
notifications**, allow browser permission, then close the tab or let presence
expire before sending a message from another account.

## Phase 3 smoke check

1. Sign in, refresh the page and confirm the session survives through refresh
   token rotation.
2. Upload an image and a file, send them, then reopen history to verify fresh
   presigned URLs.
3. Edit a text message, toggle reactions from both accounts and soft-delete the
   message.
4. Open the app in two browser profiles routed to different backend ports and
   verify every mutation appears once on both clients.
5. Revoke one device through `DELETE /api/auth/sessions/{sessionId}` and confirm
   its next refresh fails.

## Testcontainers

Backend integration tests require a running Docker-compatible daemon because
they use real MySQL and Redis containers:

```bash
docker info
./mvnw test
```

When Docker is unavailable, the Testcontainers suite is skipped and Maven still
reports the unit-test result. Re-run with Docker active before release sign-off.
