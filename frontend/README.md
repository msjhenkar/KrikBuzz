# KrikBuzz Frontend

**Every Ball. Every Moment.** — Real-time cricket match centre and fan engagement platform built with React, Vite, Tailwind CSS, TanStack Query, React Router, and native WebSockets.

## Quick Start

1. Start the Spring Boot backend on `http://localhost:8080` (with PostgreSQL and Flyway migrations applied; the `demo` match loops automatically every 2 seconds).
2. Install dependencies:
   ```bash
   npm install
   ```
3. (Optional) Copy `.env.example` to `.env` if your backend runs on a different URL.
4. Start the development server:
   ```bash
   npm run dev
   ```
   Open `http://localhost:5173`. Vite proxies `/api` and `/ws` directly to `http://localhost:8080`.

## Scripts

- `npm run dev` — Start Vite dev server with REST & WebSocket proxy
- `npm run build` — Build production bundle to `dist/`
- `npm run preview` — Preview production build locally
- `npm run lint` — Run ESLint across `src/`
- `npm test` — Run unit tests with Vitest

## Environment Variables

| Variable | Default | Description |
| --- | --- | --- |
| `VITE_BACKEND_URL` | `http://localhost:8080` | Proxy target for `/api` and `/ws` during `vite dev`. |
| `VITE_API_BASE_URL` | *(empty — same origin)* | Optional absolute backend origin for cross-origin production deployments. |
| `VITE_WS_BASE_URL` | *(empty — same origin)* | Optional absolute `ws://` or `wss://` origin for cross-origin deployments. |

## Backend Integration Notes

- **Public real-time streams (native WebSockets):**
  - Balls: `/ws?matchId={publicId}&since={lastSeq}` (deduplicated by `seq`, REST gap recovery via `/api/matches/{publicId}/balls?since={gapFrom}`, exponential backoff reconnect).
  - Leaderboard & prediction window: `/ws?matchId={publicId}&leaderboard=true`.
  - Moderated fan chat: `/ws?matchId={publicId}&chat=true[&since={lastId}]`.
- **Auth:** Uses `POST /api/auth/signup`, `POST /api/auth/login`, and `GET /api/auth/me`. JWT tokens (15-minute expiry) are kept strictly in memory.
- **Role-restricted actions:** `POST /api/matches/{publicId}/predictions` and `POST /api/matches/{publicId}/chat` require the `FAN` role.

### Known Backend Gaps (Not Mocked)

1. No `Ask the Match` / AI Q&A REST endpoint exists yet (the `Ask the Match` tab explains this and shows live verified context instead of fabricating responses).
2. No AI commentary text is included in `DeliveryResponse` payloads.
3. `SecurityConfig.java` currently requires authentication for `GET /api/matches/{publicId}`, `/score`, and `/scorecard`; guests still receive live scores and ball-by-ball updates via the public WebSocket ball stream, while the full player scorecard prompts for sign-in.
4. No endpoint returns a user's personal past prediction receipts after a page reload.
5. `MatchResponse` returns numeric `homeTeamId` / `awayTeamId` without team name/shortName fields (authenticated scorecard supplies team names; `demo` uses India `IND` vs Australia `AUS` from `V6__seed_demo_match.sql`).
