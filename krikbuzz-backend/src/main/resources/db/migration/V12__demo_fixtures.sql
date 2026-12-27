-- A demo public ID is reused. Preserve each run's original sides on rollover.
ALTER TABLE match_runs
    ADD COLUMN home_team_id bigint REFERENCES teams,
    ADD COLUMN away_team_id bigint REFERENCES teams,
    ADD COLUMN toss_winner_id bigint REFERENCES teams,
    ADD COLUMN toss_decision text CHECK (toss_decision IN ('bat','bowl')),
    ADD CHECK (home_team_id <> away_team_id),
    ADD CHECK (toss_winner_id IN (home_team_id, away_team_id));

UPDATE match_runs r SET home_team_id=m.home_team_id, away_team_id=m.away_team_id
FROM matches m WHERE m.id=r.match_id;

CREATE OR REPLACE VIEW scorecards AS
SELECT i.id AS innings_id, i.match_id, i.innings_number,
       CASE i.batting_side WHEN 'home' THEN coalesce(r.home_team_id, m.home_team_id) ELSE coalesce(r.away_team_id, m.away_team_id) END AS batting_team_id,
       coalesce(sum(d.bat_runs + d.wides + d.no_balls + d.byes + d.leg_byes + d.penalty_runs), 0) AS runs,
       count(d.dismissed_player_id) AS wickets,
       count(d.id) FILTER (WHERE d.wides = 0 AND d.no_balls = 0) AS legal_balls
FROM innings i
JOIN matches m ON m.id = i.match_id
JOIN match_runs r ON r.id = i.match_run_id
LEFT JOIN overs o ON o.innings_id = i.id
LEFT JOIN active_balls d ON d.over_id = o.id
GROUP BY i.id, m.id, r.id;
