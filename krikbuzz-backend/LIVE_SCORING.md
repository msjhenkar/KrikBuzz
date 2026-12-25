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
- The engine records a win or a tie automatically. A tie has a completed status and no winner. An admin can abandon a match using the match status endpoint. For corrections use the undo workflow below.

## Live notifications

Connect to /ws with STOMP and send Authorization: Bearer <JWT> in CONNECT.
Subscribe to /topic/matches/{publicId}/score. After each committed change the
broker sends {"type":"SCORE_CHANGED","publicId":"..."}. Refresh the score on
subscription, on notification and after reconnect. The broker is local to one server.

## Read or resume

- `GET /api/matches/{publicId}/score` returns the score, batting pair, current bowler, target, free-hit flag and match result.
- `GET /api/matches/{publicId}/balls?after=0&limit=50` returns deliveries in ascending sequence order. Pass the last returned `seq` as the next exclusive cursor. The maximum page size is 100.
- Overs use cricket notation. For example, `2.4` represents 16 legal deliveries.

## Detailed scorecards

Use the same bearer token for both read-only routes.

- `GET /api/matches/{publicId}/scorecard` returns the latest match run, winner, sequence cursor and ordered innings. Before play starts, the innings list can be empty.
- `GET /api/matches/{publicId}/innings/{inningsId}/scorecard` returns one innings from that run. Pass the positive database ID from the score response. An innings belonging to another match returns HTTP 404.

Each innings contains batting figures, remaining squad members, bowling figures, extras, partnerships, fall of wickets and over summaries. A live over appears after its first delivery. The wicket sequence number links to the delivery history.

### Counting conventions

- Batters face every delivery except wides. Strike rate is runs per 100 balls faced. The delivery data has no boundary flag, so exactly four or six runs off the bat count as a four or six, including all-run scores.
- Bowlers concede bat runs, wides and no-ball awards. Byes, leg-byes and penalties still count toward team and partnership runs. Run-outs count toward team wickets only.
- Run rate and economy use six legal balls per over. Rates are rounded to two decimal places and are null when the denominator is zero. A maiden requires six legal deliveries and no runs charged to the bowler.
- Partnerships include the wicket delivery and use legal balls for their length. An unbroken stand can remain at innings end. The scorecard displays player names from the current player records and eligibility from the saved match squad.

## Corrections

Admin POST /api/admin/matches/{publicId}/innings/{inningsId}/undo?expectedSeq=2
withdraws the last active ball of the latest innings. Repeat to rewind further
within that innings, then submit corrected balls normally. A completed result
reopens if both teams are available. Original deliveries remain in the audit
history. Refresh the entire delivery list after a correction. lastSeq can have
gaps and can exceed the last visible delivery sequence.

## Super overs

After a completed tie, an admin can POST /api/admin/matches/{publicId}/super-overs?expectedSeq=7
with the same three fields as the innings start request. The last chasing team bats
first. Start the reply via the normal innings route. Each team gets six legal
balls or two wickets, subject to squad size. Repeat for another tie. Select
players according to competition-specific eligibility rules. The API checks
squad membership and allows reuse between rounds.

## Rain interruptions

Admin PATCH /api/admin/matches/{publicId}/chase applies to the active second innings.
Use the total revised allocation in legal balls, including balls already bowled.
For example, to apply a target issued by the match officials, send

```json
{"expectedSeq":86,"ballLimit":90,"target":125}
```

For Standard D/L, supply the two total available resource percentages instead.
Use the [ICC Standard Edition resource tables](https://images.icc-cricket.com/image/upload/prd/orlbya4cqyhqaceje3b2.pdf)
to account for interruptions. Include g50 when the second team has greater resources.
The server calculates the target from these values. Use the explicit target field
for a professional DLS result calculated by officials.

```json
{"expectedSeq":86,"ballLimit":90,"firstResources":56.6,"chaseResources":45.2}
```

Refresh lastSeq after a revision or super-over start. A revision may decide the match immediately.

## Competition statistics

Authenticated GET routes

- /api/players/{id}/stats returns career figures for completed matches where
  the player appeared at the crease or bowled. Undefined averages are null.
- /api/tournaments/{id}/leaderboards?limit=10 ranks batters by runs then
  strike rate and bowlers by wickets then economy. Limit is 1 through 100.
- /api/tournaments/{id}/standings includes scheduled teams, awards two points
  for wins and one for ties or abandonment, then sorts by points, NRR, wins and ID.
  Aggregate NRR counts the full allocation for all-out teams. Revised games
  credit the first team with target minus one over the revised allocation.
  Abandonments contribute no runs or balls.

Super overs determine the winner but do not contribute individual figures or NRR.
