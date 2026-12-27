# KrikBuzz Live

Follow a simulated T20 match ball by ball, predict the next over, chat with other fans and ask questions about the scorecard. The public match ID is `demo`. The simulator starts another game when the current one ends and keeps the delivery sequence increasing across games.

**[Open the live match](https://krikbuzz-so21.onrender.com/matches/demo)** · [Production homepage](https://krikbuzz-so21.onrender.com/) · [API health](https://krikbuzz-so21.onrender.com/api/health)

[Test logins](#test-logins) · [Feature status](#feature-status) · [AI usage log](#ai-usage-log) · [Architecture, data model and trade-offs](ARCHITECTURE.md) · [API contract](ARCHITECTURE.md#public-contract)

## Try the match

1. Open the [live demo](https://krikbuzz-so21.onrender.com/matches/demo) without signing in. Explore **Overview** and **Scorecard**. The server schedules a delivery every two seconds even when nobody is watching. Wides and no-balls advance the feed without using a legal ball.
2. In **Ball-by-Ball**, enable **Local commentary**. Use **Load previous match** to review an earlier game and **Back to live** to return.
3. Ask **Who is the top scorer?** after a few deliveries. Then ask **Who will win tomorrow?** to check that unsupported questions receive a refusal.
4. Sign in as a fan. Pick `0-5`, `6-10` or `11+` in **Predictions** before the next over starts. Check **Leaderboard** after the over.
5. Open a second browser profile with another fan account. Compare the scores and exchange messages in **Live Chat**.

## Feature status

These entries describe the repository implementation. Live performance and accessibility checks remain open.

| Requirement | Status | Behavior and limits |
| --- | --- | --- |
| M1 · Auth and roles | Implemented | Signup and login issue bearer JWTs. The server restricts predictions and chat to fans and simulation to admins. |
| M2 · Live feed | Implemented | PostgreSQL stores sequenced deliveries, runs, wickets and legal-ball totals. The scoreboard calculates overs and run rate. The demo needs a running backend. |
| M3 · Realtime | Live test pending | WebSocket fan-out and ordered replay use the last applied sequence. The 50-client, one-second target has not been verified on a public deployment. |
| M4 · Predictions | Implemented | One pick per fan per over. The first delivery locks the over, including a wide or no-ball. Exact, adjacent and other buckets earn 10, 3 and 0 points. Standings update live. |
| M5 · Chat | Provider-dependent | Match chat allows five messages per user per ten seconds. Excess requests return 429. Local screening and optional model review block abuse with 422. |
| M6a · Commentary | Partial | A background worker formats a stored line from each delivery's facts. Per-ball LLM generation is missing. |
| M6b · Ask the match | Provider-dependent | Common questions work locally. A configured model can classify signed-in questions. The server calculates answers from recorded data and refuses unsupported requests. |
| M7 · Product quality | Manual checks pending | Responsive views, connection feedback and accessible labels are present. Verify narrow layouts, loading, empty, error and retry states, keyboard navigation and screen-reader announcements. |
| G1 · Redis scaling | Not implemented | The socket hub, simulator and chat limiter assume one application instance. |
| G2 · Innings summary | Provider-dependent | Completed innings have a recap and three recorded highlights covering fours, sixes and extras. Local text is used when the model is unavailable. |
| Bonus | No bonus claimed | Wicket push notifications, offline PWA scorecards and voice questions are outside the verified feature set. |

## Local setup

Use JDK 21 or later, Node.js 22 or later with npm, and a running PostgreSQL server. The backend includes the Maven wrapper. The examples use PowerShell on Windows.

### 1. Get the code and prepare PostgreSQL

```powershell
git clone https://github.com/msjhenkar/KrikBuzz.git
Set-Location KrikBuzz
```

Create an empty database called `krikbuzz` owned by your application user. For a fresh local installation, open `psql` as a PostgreSQL administrator and run the following once. The password prompt avoids putting the password in the command.

```sql
CREATE ROLE krikbuzz_app LOGIN;
\password krikbuzz_app
CREATE DATABASE krikbuzz OWNER krikbuzz_app;
```

### 2. Configure the backend

The root [`.env.example`](.env.example) doubles as a Spring properties template. Spring imports the private copy below. It does not load a root `.env` automatically. Skip the copy if you already have a local configuration.

```powershell
Copy-Item .env.example krikbuzz-backend/application-local.properties -NoClobber
node -p "require('crypto').randomBytes(32).toString('base64')"
```

Edit `krikbuzz-backend/application-local.properties`, which Git ignores. Alternatively, supply these four variables through the backend process environment.

| Setting | Value |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/krikbuzz` for the local database |
| `DB_USERNAME` | `krikbuzz_app` or your existing database owner |
| `DB_PASSWORD` | The password for that role |
| `JWT_SECRET` | The generated Base64 value containing at least 32 random bytes. Keep it stable across restarts. |

Keep keys and passwords out of Git, screenshots and all `VITE_*` variables. The default configuration makes no external model calls.

### 3. Start Spring Boot

From the repository root, run the following and leave the terminal open. Flyway applies migrations and seeds the demo on startup.

```powershell
Set-Location krikbuzz-backend
.\mvnw.cmd spring-boot:run
```

Check [backend health](http://localhost:8080/api/health) for `{"status":"ok"}`.

### 4. Start React

In a second terminal at the repository root, run the following.

```powershell
Set-Location frontend
npm ci
npm run dev
```

Open [the match centre](http://localhost:5173/matches/demo). Vite forwards `/api` and `/ws` to port 8080. For custom endpoints, use [frontend/.env.example](frontend/.env.example) as a template for `frontend/.env.local`. Leave the API and WebSocket base URLs empty for same-origin hosting.

## Test logins

There are no pre-seeded accounts. For a quick fan test, [sign up](http://localhost:5173/signup) with a unique email and use the same credentials at [login](http://localhost:5173/login). On a fresh local database, the following PowerShell example creates two disposable accounts and prints their generated login details only in your terminal. Run it once with the backend running.

```powershell
$ErrorActionPreference = 'Stop'
foreach ($role in 'fan', 'admin') {
    $email = "$role@example.test"
    $password = node -p "require('crypto').randomBytes(18).toString('hex')"
    $body = @{ name = "Demo $role"; email = $email; password = $password } | ConvertTo-Json
    Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/api/auth/signup' -ContentType 'application/json' -Body $body | Out-Null
    [pscustomobject]@{ Email = $email; Password = $password }
}
```

Both start as fans. On **your own fresh local database**, verify that you created the second account, then run this as the database owner to promote it.

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.test' RETURNING email, role;
```

Sign in again for a fresh token. Use `fan@example.test` for chat and predictions and `admin@example.test` for the [admin dashboard](http://localhost:5173/admin), each with its generated password. These accounts exist only in the database where you created them. Keep deployed admin credentials private.

## Live data and replay

The client loads `GET /api/matches/demo/deliveries` for the latest run and its `lastSeq`. Use `?beforeRun=<runNumber>` for an earlier game. The socket starts at the last applied sequence. For example, after receiving 42, reconnect to `/ws?matchId=demo&since=42` to receive 43 onward. Append `&chat=true` or `&leaderboard=true` on separate connections.

These requests exercise the public API without a login.

```powershell
$api = 'http://localhost:8080/api'
Invoke-RestMethod "$api/matches"
$cursor = (Invoke-RestMethod "$api/matches/demo/deliveries").lastSeq
Start-Sleep -Seconds 5
(Invoke-RestMethod "$api/matches/demo/balls?since=$cursor").balls
Invoke-RestMethod -Method Post -Uri "$api/matches/demo/ask" -ContentType 'application/json' -Body '{"question":"Who is the top scorer?"}'
```

The [full contract](ARCHITECTURE.md#public-contract) lists signup, login, predictions, leaderboard, chat, questions and admin simulation. The [architecture guide](ARCHITECTURE.md) explains ordering, transaction boundaries and scaling limits.

## AI usage log

### Development assistance

| Tool | Work performed | Verification and limits |
| --- | --- | --- |
| OpenAI Codex | Reviewed the implementation against the assignment, suggested deployment steps, ran local checks and prepared the architecture, README and environment template. | Compared routes and configuration with source files. Local test results are listed below. Production health, WebSocket delivery and HTTP replay were checked. Provider behavior remains unverified. |

### Runtime AI

The backend shares one chat-completions provider across three workloads. To enable it, uncomment the provider settings in the private properties file and set `krikbuzz.moderation.url` to the full HTTPS endpoint, `krikbuzz.moderation.model` to the provider's model name and `krikbuzz.moderation.api-key` when required. Set both `krikbuzz.ai.global-per-day` and the relevant workload limit above zero. The [template](.env.example) lists the equivalent hosted environment variables.

| Workload | Provider input | Default daily limit | Fallback |
| --- | --- | --- | --- |
| Moderation | Borderline chat text | `moderation-per-day=25` | Unresolved messages are blocked. |
| Questions | Signed-in user's question for intent classification | `questions-per-day=0` | Local intent matching and scorecard lookup, or a refusal. |
| Generation | Recorded innings facts for milestone and final summaries | `generation-per-day=0` | Local summary and recorded highlights. |

The global default is zero. Delivery commentary stays local even when generation is enabled. The worker processes up to four pending deliveries per batch. Viewers share stored lines from `GET /api/matches/demo/commentary?since=0`.

Admins can inspect daily reservations with `GET /api/admin/ai-usage` or run [Get-AiUsage.ps1](krikbuzz-backend/Get-AiUsage.ps1) against the local database. PostgreSQL counts attempts by UTC day, including failed requests. Restarting the app preserves those counts. These counters measure attempts, not provider billing.

## Tests and live verification

Run each block from the repository root. The backend script starts and stops an isolated PostgreSQL instance. If PostgreSQL is installed outside the default PostgreSQL 19 folder, pass `-PgBin` with the path to its `bin` directory.

```powershell
Set-Location krikbuzz-backend
.\Test-AuthPostgres.ps1
```

```powershell
Set-Location frontend
npm test
npm run lint
npm run build
```

**Local results on 27 December 2026.** All 32 frontend tests passed, the build succeeded and lint reported one Fast Refresh warning. The 104 backend tests passed before the always-running clock change. A subsequent focused run of `ViewerDemandTest` failed because it expects the simulator to pause without viewers. The full backend suite needs another run after that test is aligned with the always-live requirement.

**Production checks.** KrikBuzz opened in an incognito window. The health endpoint returned `{"status":"ok"}`. Starting from sequence 18, the WebSocket delivered balls 19, 20 and 21 in order. HTTP replay returned the same three deliveries. Remaining checks include reconnect recovery, the 50-client latency target, both roles, blocked chat, prediction locks and provider-backed features.
