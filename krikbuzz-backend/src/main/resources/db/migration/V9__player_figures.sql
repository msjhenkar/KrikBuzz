-- One row per player and completed regulation match. Exclude superseded runs.
CREATE VIEW player_figures AS
WITH deliveries AS (
    SELECT b.*, m.tournament_id
    FROM active_balls b JOIN overs o ON o.id=b.over_id
    JOIN innings i ON i.id=o.innings_id
    JOIN matches m ON m.id=b.match_id
    WHERE m.status='completed' AND i.innings_number<=2
      AND i.match_run_id=(SELECT id FROM match_runs WHERE match_id=m.id ORDER BY run_number DESC LIMIT 1)
)
SELECT match_id, tournament_id, p.player_id,
    bool_or(p.player_id<>bowler_id) AS batted,
    sum(CASE WHEN p.player_id=striker_id THEN bat_runs ELSE 0 END) AS runs,
    count(*) FILTER (WHERE p.player_id=striker_id AND wides=0) AS faced,
    count(*) FILTER (WHERE p.player_id=dismissed_player_id) AS outs,
    count(*) FILTER (WHERE p.player_id=striker_id AND bat_runs=4) AS fours,
    count(*) FILTER (WHERE p.player_id=striker_id AND bat_runs=6) AS sixes,
    count(*) FILTER (WHERE p.player_id=bowler_id AND is_legal) AS bowled,
    sum(CASE WHEN p.player_id=bowler_id THEN bat_runs+wides+no_balls ELSE 0 END) AS conceded,
    count(*) FILTER (WHERE p.player_id=bowler_id AND dismissed_player_id IS NOT NULL
                     AND wicket_type <> 'RUN_OUT') AS wickets
FROM deliveries CROSS JOIN LATERAL (VALUES (striker_id),(non_striker_id),(bowler_id)) p(player_id)
GROUP BY match_id,tournament_id,p.player_id;
