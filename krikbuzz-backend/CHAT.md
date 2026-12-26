# Fan chat

Open [the local match page](http://localhost:8080/predictions.html#chat) after starting the backend.
Anyone can read approved messages. Sign up or sign in as a fan to post.

## HTTP

Send a fan's bearer token and a JSON body to `POST /api/matches/demo/chat`.

```json
{"text":"What a finish!"}
```

The server trims messages, rejects blank text and limits input to 500 characters.
Successful submissions return HTTP 201 and the public message. The server gets
the sender's ID from the verified token. Client-supplied names or roles cannot
override it.

| Status | Meaning |
| --- | --- |
| 400 | Invalid message, history cursor or limit |
| 401 / 403 | Missing or invalid credentials / account lacks the FAN role |
| 404 | Unknown match |
| 422 | Blocked by moderation |
| 429 | Rate limit reached. Wait the number of seconds in the Retry-After header. |
| 503 | Configured model could not provide a valid moderation decision |

The sliding limit is five valid submission attempts per account across all matches
in ten seconds. Blocked attempts count. Rejected retries do not extend the window.
The limiter runs in memory and resets on process restart. Multiple backend instances
would require a shared limiter and a shared notification channel.

## History and live updates

- `GET /api/matches/demo/chat` returns the latest 50 approved messages in ascending ID order.
- `GET /api/matches/demo/chat?since=123&limit=50` returns messages with IDs greater than 123.
  The limit can range from 1 to 100.
- `/ws?matchId=demo&chat=true` sends the latest 50 messages and then live updates.
  Reconnect with `&since=123` using the last received chat ID. Use a separate
  connection for balls or standings. Chat IDs are independent of ball sequences.

```json
{"type":"chat","id":124,"matchId":"demo","userId":42,"name":"Mira","text":"What a finish!","createdAt":"2026-12-26T12:00:00Z"}
```

Only approved text is saved. An insert takes a short per-match PostgreSQL advisory
lock so chat IDs follow commit order. Moderation completes before this transaction
starts. A writer wakes after commit and reads from each fan's last delivered ID.

## Moderation settings

By default the app uses local abuse checks and a small nearest-neighbour classifier
trained on English and Hinglish examples. Its coverage is limited, especially for
new slang and other languages. For LLM moderation, configure these properties in
the ignored `application-local.properties` or supply them through deployment secrets.

```properties
krikbuzz.moderation.url=https://your-provider.example/v1/chat/completions
krikbuzz.moderation.model=your-model-id
krikbuzz.moderation.api-key=your-provider-key
```

Use the complete URL of an OpenAI-compatible chat completions endpoint. Plain
HTTP is allowed only on loopback for local models. The key can be omitted for a
local endpoint that accepts requests without authentication.

In this mode explicit abuse checks still run first. Remaining text goes to the
configured model as a user message without the account token, user ID or email.
Only a strict ALLOW response permits publication. BLOCK returns 422. Timeout,
provider errors and invalid responses return 503 without publishing the text.

Run `Test-AuthPostgres.ps1` from the backend directory on Windows for the isolated
PostgreSQL suite. The tests use the offline classifier and a loopback HTTP stub,
so they do not require a paid inference endpoint.
