# Limited-overs scoring

Use a bearer token. Authenticated users can read scores and deliveries. Only admins can start innings and record deliveries. Replace the example match, team, innings and player IDs with IDs from your database.

## Start play

Schedule a match with a positive overs limit and set its status to `live` through the match API. Give each team at least two players. The first innings snapshots both rosters for the match run. Resolve players shared by both teams before starting. For a standard XI, put the eleven selected players on each roster.

```http
POST /api/admin/matches/{publicId}/innings
Content-Type: application/json

{"battingTeamId":1,"strikerId":11,"nonStrikerId":12}
```

The response includes `lastSeq` and an ordered `innings` list. Use the active entry's `inningsId` for scoring. Start the second innings with the same endpoint, selecting the other team and its opening pair. The engine sets the target to the first score plus one.

## Record a delivery

```http
POST /api/admin/matches/{publicId}/innings/{inningsId}/balls
Content-Type: application/json

{"expectedSeq":0,"bowlerId":21,"batRuns":1}
```

Use the latest match-wide `lastSeq` for every delivery, including wides and no-balls. On HTTP 409, refresh the score and inspect recent deliveries before retrying. A successful write returns HTTP 201 and the updated score.

Run fields default to zero. Examples below are independent delivery bodies.

```json
{"expectedSeq":1,"bowlerId":21}
```

```json
{"expectedSeq":1,"bowlerId":21,"noBalls":1,"batRuns":4}
```

```json
{"expectedSeq":1,"bowlerId":21,"dismissedPlayerId":12,"wicketType":"CAUGHT","nextBatterId":13}
```

- Enter `wides` as the total wide award including the automatic run. Set `noBalls` to 1 for a no-ball. Use `byes`, `legByes` and `penaltyRuns` for other extras.
- Strike changes on odd completed runs and again after six legal deliveries. Automatic extras and penalties do not change ends. Keep the same bowler throughout the over and change bowler for the next one.
- Supported dismissals are `BOWLED`, `CAUGHT`, `LBW`, `STUMPED`, `HIT_WICKET` and `RUN_OUT`. Only run-outs are supported on a no-ball or free hit. A wide during a free hit carries it forward. For run-outs, ends are inferred from completed runs. Crossing during an unfinished run is not tracked.
- Supply a new eligible batter on a wicket unless the innings ends. Innings end at the over limit, at ten wickets or one fewer wicket than the squad size, whichever comes first, or when the target is reached.
- The engine records a win or a tie automatically. A tie has a completed status and no winner. An admin can abandon a match using the match status endpoint. Super overs, revised targets and manual corrections are outside this workflow.

## Read or resume

- `GET /api/matches/{publicId}/score` returns the score, batting pair, current bowler, target, free-hit flag and match result.
- `GET /api/matches/{publicId}/balls?after=0&limit=50` returns deliveries in ascending sequence order. Pass the last returned `seq` as the next exclusive cursor. The maximum page size is 100.
- Overs use cricket notation. For example, `2.4` represents 16 legal deliveries.
