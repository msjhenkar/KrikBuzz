# KrikBuzz Live architecture

KrikBuzz runs a React client against one Spring Boot application and PostgreSQL. The public match ID `demo` stays stable across simulated games. Each game has its own run, innings and standings. A delivery cursor belongs to the match, so reconnecting fans can replay across game boundaries.

## System diagram

```mermaid
flowchart LR
    UI["React client"] -->|HTTP /api| API
    UI <-->|WebSocket /ws| Hub
    subgraph App["Spring Boot · one instance"]
        API["Controllers and Spring Security"]
        Clock["DemoClock · every 2 seconds"] --> Sim["DemoSimulator"]
        API -->|Admin simulate| Sim
        Sim --> Score["ScoringService"]
        API --> Features["Auth, predictions, chat and Ask"]
        Score -->|After commit| Hub["BallSocket"]
        Features -->|Chat after commit| Hub
        Worker["CommentaryWorker"]
    end
    Score --> DB[("PostgreSQL")]
    Features <--> DB
    Hub -->|Read ordered pages| DB
    Worker <--> DB
    Worker -->|Innings summaries| Model["Optional LLM provider"]
    Features -->|Question intent and chat review| Model
```

The browser uses relative API and socket paths by default. Vite proxies them in development. A same-origin production deployment must forward `/api/*` and the `/ws` upgrade to Spring before applying the React route fallback. Flyway applies the [schema migrations](krikbuzz-backend/src/main/resources/db/migration) on startup. Hibernate validates the mapped schema.

## Data model

The diagram shows the main ownership relationships. The migration files define the complete keys, views and triggers.

```mermaid
erDiagram
    teams ||--o{ team_players : lists
    players ||--o{ team_players : joins
    matches ||--o{ match_runs : repeats
    match_runs ||--o{ match_squads : selects
    players ||--o{ match_squads : plays
    match_runs ||--o{ innings : contains
    innings ||--o{ overs : contains
    overs ||--o{ balls : records
    users ||--o{ predictions : submits
    overs ||--o{ predictions : receives
    users ||--o{ match_leaderboard : earns
    match_runs ||--o{ match_leaderboard : ranks
    users ||--o{ chat_messages : writes
    matches ||--o{ chat_messages : hosts
    balls ||--o| commentaries : queues
    balls ||--o| live_innings_summaries : marks
    innings ||--o| innings_summaries : concludes
```

| Record | Key or invariant | Why it matters |
| --- | --- | --- |
| users | Unique normalized email, password hash and role | One identity across matches |
| matches, match_runs | Unique public ID, unique (match_id, run_number), at most one live run per match | A new game can start without overwriting the previous game |
| teams, players, team_players, match_squads | A team roster and a run-specific player selection | A historical game retains its participants |
| innings, overs | Unique innings number within a run and over number within an innings | The same over number can recur in a chase or later game |
| balls | Unique (match_id, seq) and (over_id, sequence_number) | Stable replay order, including illegal deliveries |
| predictions, match_leaderboard | One pick per (user_id, over_id) and one standing per (match_run_id, user_id) | Concurrent submissions cannot create duplicate picks |
| chat_messages | Match, author and message ID | Chat has its own history cursor |
| commentaries, live_innings_summaries, innings_summaries | One commentary or milestone per relevant ball and one final summary per innings | Viewers share stored results |
| ai_daily_usage | UTC day and workload counters | Reservations survive restarts and include failed attempts |

## Public contract

Replace `:id` or `<id>` with the public match ID, for example `demo`. Protected requests use `Authorization: Bearer <token>`.

| Method and route | Request and behavior |
| --- | --- |
| `GET /api/health` | Returns `{"status":"ok"}`. This checks the HTTP handler only. |
| `POST /api/auth/signup` | Send `{email,password,name}`. Returns `{token,user}`. |
| `POST /api/auth/login` | Send `{email,password}`. Returns `{token,user}`. |
| `GET /api/matches` | Lists matches. |
| `GET /api/matches/:id/balls?since=<seq>` | Returns `{"balls":[...]}` with all later deliveries in ascending order. Include `since` to select this response shape. |
| `/ws?matchId=<id>&since=<seq>` | WebSocket frames include `"type":"ball"` and an increasing integer `seq`. |
| `POST /api/matches/:id/predictions` | Fan sends `{innings,over,bucket}`. Buckets are `0-5`, `6-10` and `11+`. |
| `GET /api/matches/:id/leaderboard` | Returns current standings. |
| `POST /api/matches/:id/chat` | Fan sends `{text}`. Blocked content returns 422. Rate limiting returns 429. |
| `POST /api/matches/:id/ask` | Send `{question}`. The response contains `answer` and source metadata. |
| `POST /api/matches/:id/simulate` | Admin only. Advances the demo by one delivery. |

## How the mandatory features work

### M1 · Authentication and roles

Signup creates a fan account. Spring Security uses BCrypt with cost 12 and signed HS256 JWTs. The decoder validates issuer, timestamps, expiry, subject and role. Server rules restrict chat and picks to fans and simulation and administration to admins. The public match feed requires no login. Keep the signing key and database credentials outside source control.

### M2 · Live scoring and the demo loop

[DemoClock](krikbuzz-backend/src/main/java/com/krikbuzz/krikbuzz/service/DemoClock.java) schedules a tick every two seconds by default, even with no viewers. The scheduler and admin simulation use the same transactional simulator. Scoring locks the match row, checks the current state and writes the delivery. PostgreSQL assigns its sequence and cumulative runs, wickets and legal-ball count. A completed chase or final innings opens a fresh run under the same public ID.

A wide or no-ball advances the replay cursor but does not consume a legal ball. With 17 legal balls, the scoreboard reads 2.5 overs. Run rate uses runs × 6 / legal balls, with a separate zero-ball case. Decimal-looking over notation must never be used as the divisor.

### M3 · Fan-out and ordered recovery

1. The [React stream hook](frontend/src/hooks/useBallStream.js) starts from a delivery snapshot and its last sequence. On reconnect it sends the last applied cursor.
2. [BallSocket](krikbuzz-backend/src/main/java/com/krikbuzz/krikbuzz/realtime/BallSocket.java) registers the session before the first history read. A commit during replay can therefore signal the session.
3. A single writer per connection reads ascending pages of up to 100 records, sends each frame and advances its cursor after sending. Connections at the same cursor can share the first page and its serialized frames for a given update.
4. Commit signals can coalesce. Each signal prompts another read from the cursor, so multiple deliveries remain recoverable even if only one wake-up is pending. If a send fails, the client reconnects from its own last applied sequence.

For example, a fan reconnecting at 42 while 43 and 44 are stored receives 43, 44 and then 45 even if 45 commits during replay. The client can refresh its current-run snapshot if it detects a gap. Separate sockets use `&chat=true` and `&leaderboard=true`.

The one-second target for 50 simultaneous clients requires a live measurement. Record commit and receipt times with synchronized clocks, check every client for gaps and duplicates, then disconnect a client for several balls and compare its replay with the HTTP history.

### M4 · Prediction locking and settlement

[PredictionService](krikbuzz-backend/src/main/java/com/krikbuzz/krikbuzz/service/PredictionService.java) takes a shared match-row lock while checking the next unstarted over and inserting the pick. Scoring takes a conflicting write lock. This serializes the first delivery against submissions, even when that delivery is a wide. A database uniqueness constraint resolves simultaneous duplicate picks. Settlement awards 10 points for the exact bucket, 3 for an adjacent bucket and 0 otherwise. Updated standings are available after commit.

### M5 · Fan chat and moderation

The controller authenticates the fan and applies a per-user limit of five messages per ten seconds. A 429 response includes `Retry-After`. Normalization, abuse patterns and a local classifier screen text. Borderline messages require an explicit provider approval. Unavailable review blocks those messages with HTTP 422. Inference runs outside the chat write transaction. Accepted messages are stored before publication.

### M6 · Commentary, questions and summaries

- **Per-ball commentary is partial.** The database queues work on delivery insertion. [CommentaryWorker](krikbuzz-backend/src/main/java/com/krikbuzz/krikbuzz/service/CommentaryWorker.java) polls every 400 ms for up to four pending records and formats player names, runs, extras and dismissals locally. This keeps commentary off the scoring path. The current implementation does not generate each line with an LLM, even with a provider configured.
- **Ask the match.** [MatchInsights](krikbuzz-backend/src/main/java/com/krikbuzz/krikbuzz/service/MatchInsights.java) can ask the model to classify a signed-in fan's question into an allowed intent. The server calculates the answer from the stored scorecard. Local rules also recognize common questions. Unsupported requests receive “I can't answer that from the recorded match data.” A wrong classification can select the wrong statistic, but model-written numbers never supply the answer.
- **G2 innings summaries.** Five-over milestones and completed innings can use model-generated summaries with local fallbacks. The three final highlights come from recorded fours, sixes and extras. Generated prose still requires factual review.
- **Provider limits.** External calls default to disabled. A configured endpoint, model and positive global and workload allowances are required. The database reserves daily usage before HTTP calls. Process-local limits also bound concurrency and request rates. Admins can inspect usage at `GET /api/admin/ai-usage`.

### M7 · Client quality

The match centre separates score, deliveries, predictions, standings, chat and questions into views. [ConnectionStatus](frontend/src/components/ui/ConnectionStatus.jsx) uses a polite live region. The commentary switch has an accessible label and state. Verify loading, empty, offline, retry and error states on a narrow screen, then navigate with a keyboard and check announcements with a screen reader. These checks remain part of live acceptance.

## Trade-offs and scaling

| Decision | Benefit | Cost or next step |
| --- | --- | --- |
| One Spring process | Simple local events and one simulator | A sleeping host pauses play. Two independent processes would each tick and miss each other's local events. G1 Redis fan-out is not implemented. |
| PostgreSQL-backed replay | Durable ordered history across reconnects and restarts | Large reconnect bursts at different cursors amplify reads. The full HTTP history response can grow indefinitely. Prefer recent snapshots for initial loads. |
| Match-row serialization | Predictable scoring and pick cutoffs | Writes to one hot match contend. Keep inference outside the critical section. |
| Local fallback and provider quotas | The feed remains usable during provider outages | Template commentary cannot meet the per-ball LLM requirement. Free-form summaries have weaker grounding than server-computed answers. |

At 100,000 fans, measure outbound bandwidth, socket memory, slow-client backlog and database replay reads first. A two-second delivery interval implies roughly 50,000 ball-frame sends per second on average, concentrated in bursts. A one-second delivery target requires sending each burst to all 100,000 fans within that second.

A scale-out design would elect one simulator leader, distribute committed match notifications to WebSocket nodes through Redis pub/sub, share rate limits and bound each connection's backlog. Keep PostgreSQL as the replay source because pub/sub can lose notifications during disconnects. Reconcile cursors after reconnect and periodically check for missed updates. Load-test synchronized reconnects as well as steady play before claiming capacity.
