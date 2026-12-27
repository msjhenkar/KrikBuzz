# KrikBuzz

KrikBuzz is a live cricket scoring and fan engagement app. Its built-in demo simulates an India vs Australia T20 match. Everyone watching sees the same deliveries, score and standings as the match unfolds.

The React frontend connects to a Spring Boot backend over HTTP and WebSockets. PostgreSQL stores match history, chat and predictions. **You can run the demo without a Groq account or API key.**

## How to use KrikBuzz

Once the app is running, open the [demo match](http://localhost:5173/matches/demo). If you're setting it up for the first time, start with [Run locally](#run-locally).

1. **Watch the match.** Keep the match page visible. The simulator adds a delivery roughly every two seconds and pauses when nobody is watching. The homepage preview alone won't start it.
2. **Follow the score.** Use **Overview** for the current match situation and **Scorecard** for batting and bowling figures. Open **Ball-by-Ball** to follow deliveries, turn on commentary or revisit a previous match.
3. **Ask the Match.** Try “Who is the top scorer?” after a few deliveries. Answers use recorded match data. Unsupported questions get a fallback response.
4. **Join the crowd.** [Create a fan account](http://localhost:5173/signup) or [sign in](http://localhost:5173/login) to post in **Live Chat** and submit predictions.
5. **Predict the next over.** In **Predictions**, choose a run range before the first delivery of the next available over. Each fan gets one pick per over. Even a wide or no-ball locks the pick. Check **Leaderboard** for the standings.

To try the shared experience, open the same match in a second browser profile. Use a different fan account to chat and compete against your first account.

## Run locally

Install JDK 21 or later, Node.js 22 or later with npm, and PostgreSQL. The commands below use PowerShell.

```powershell
git clone https://github.com/msjhenkar/KrikBuzz.git
cd KrikBuzz
```

### 1. Configure the database

Create an empty PostgreSQL database named `krikbuzz` owned by your application user. Generate a signing key for login tokens.

```powershell
node -p "require('crypto').randomBytes(32).toString('base64')"
```

Create `krikbuzz-backend/application-local.properties`. Replace the username and password with your database credentials and paste the generated key into `JWT_SECRET`. Keep this file private.

```properties
DB_URL=jdbc:postgresql://localhost:5432/krikbuzz
DB_USERNAME=your_database_user
DB_PASSWORD=your_database_password
JWT_SECRET=base64_encoded_random_key
```

### 2. Start the backend

From the repository root, run these commands and leave the terminal open. Flyway creates the tables and seeds the demo on startup.

```powershell
cd krikbuzz-backend
.\mvnw.cmd spring-boot:run
```

### 3. Start the frontend

Open a second terminal at the repository root.

```powershell
cd frontend
npm ci
npm run dev
```

Open [KrikBuzz](http://localhost:5173/matches/demo). Vite forwards `/api` and `/ws` requests to the backend on port 8080.

## Administrator access

New accounts start as fans. To try the admin tools on your local installation, register an account first. The database owner can then run the following SQL using that account's email.

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'your-account@example.com';
```

Sign out and back in to refresh your permissions. Open the [admin dashboard](http://localhost:5173/admin) to access scoring, simulation controls and match monitoring.

## Optional language model

By default, KrikBuzz generates commentary and innings summaries locally, answers common questions from the scorecard and checks chat locally. The global daily limit of zero disables all external model calls, even with a provider key configured.

```properties
krikbuzz.ai.global-per-day=0
krikbuzz.ai.moderation-per-day=25
krikbuzz.ai.generation-per-day=0
krikbuzz.ai.questions-per-day=0
```

To enable a provider, follow the [moderation configuration guide](krikbuzz-backend/CHAT.md#moderation-settings). Both the global limit and the relevant feature limit must be positive.

- **Moderation** sends only borderline messages for review. If no review is available, those messages are blocked.
- **Generation** shares one allowance for commentary and recaps. It can send player names, delivery facts and innings totals.
- **Questions** can send unrecognized questions from signed-in fans for classification. The backend computes answers from match data.

PostgreSQL tracks daily attempts across instances by UTC date. Failed attempts count, and restarting the backend doesn't reset the database counters. Each process also limits concurrent calls and attempts per minute and rolling 24 hours. Request limits don't guarantee a spending cap.

## Live data


Under Ball-by-Ball, turn on AI commentary to request generated lines for new deliveries. The client sends match, commentary or hidden on its ball socket. Leaving the tab turns commentary off. A single generated line is shared across viewers. Without subscribers the worker saves a local description. Innings recaps remain automatic.

The homepage and match centre start with GET /api/matches/demo/deliveries. This returns both innings of the latest run and a lastSeq cursor, even if the run is still empty. The client opens its ball socket at that cursor. Use Load previous match in Ball-by-Ball to request one earlier run with ?beforeRun=<runNumber>. Back to live restores the current feed without changing the live scoreboard.

Sequences continue across loops. Reconnect at `/ws?matchId=demo&since=42` or fetch `/api/matches/demo/balls?since=42`. Use separate sockets with `&chat=true` or `&leaderboard=true`. The hub and chat limiter run on a single server. See [predictions](krikbuzz-backend/PREDICTIONS.md) and [chat](krikbuzz-backend/CHAT.md).

The database queues commentary on insert. The worker processes up to four deliveries per batch. The feed reads the latest 500 completed lines after a sequence and the last innings recap from `GET /api/matches/demo/commentary?since=0`. Ask questions with `POST /api/matches/demo/ask` and JSON `{"question":"Who is the top scorer?"}`. Only the server renders answers from the current match run.

## Tests

Run `.\Test-AuthPostgres.ps1` from the backend directory on Windows for the isolated PostgreSQL suite. Pass `-PgBin` for a different PostgreSQL binary directory. In frontend run `npm test`, `npm run lint` and `npm run build`.
