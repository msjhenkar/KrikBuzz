# Over predictions

Start the Spring Boot backend and open [the predictions page](http://localhost:8080/predictions.html).
Anyone can watch the standings. Sign in or create a fan account to pick a range.
The page keeps the bearer token in memory until sign-out or reload.

## Submit a pick

Send a FAN bearer token with `POST /api/matches/demo/predictions`.

```json
{"innings":1,"over":2,"bucket":"6-10"}
```

Innings and overs start at 1. Use the next unstarted over in the live innings.
The server accepts one pick per fan per over. A wide or no-ball locks that over
even when the legal delivery count is still zero. The optional numeric `runId`
from the live snapshot prevents a delayed pick from applying to a later demo loop.

| Status | Meaning |
| --- | --- |
| 201 | Saved. The response includes the prediction ID, run ID, innings, over and bucket. |
| 400 | Invalid request or bucket |
| 401 / 403 | Missing or invalid credentials / account lacks the FAN role |
| 404 | Unknown match |
| 409 | Duplicate pick, stale run or wrong over |

## Read standings

`GET /api/matches/demo/leaderboard` returns a ranked array. Use `?runId=123`
to read an earlier run of the same match. The leaderboard starts empty each run.

Connect to `/ws?matchId=demo&leaderboard=true` for a snapshot on connection and
updates when play opens, an over starts or an over finishes. Reconnect for the
latest snapshot. Use the regular `/ws?matchId=demo&since=0` stream separately for balls.

```json
{
  "type": "leaderboard",
  "runId": 1,
  "lastSeq": 7,
  "next": {"innings": 1, "over": 3},
  "leaderboard": [
    {"rank": 1, "userId": 42, "name": "Mira", "points": 10, "totalPredictions": 1, "correctPredictions": 1}
  ]
}
```

A null `next` means the window is closed. Predictions on overs that never start
do not count. Completed overs include extras and shortened overs at innings end.

| Pick / actual | 0?5 | 6?10 | 11+ |
| --- | ---: | ---: | ---: |
| 0?5 | 10 | 3 | 0 |
| 6?10 | 3 | 10 | 3 |
| 11+ | 0 | 3 | 10 |

The match lock serializes scoring against submissions. A unique database constraint
rejects duplicates. The scoring transaction settles only unscored picks, updates
the totals and publishes after commit. Ties break by exact picks, then user ID.
