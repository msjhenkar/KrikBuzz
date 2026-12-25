DO $$
DECLARE
    home bigint;
    away bigint;
    game bigint;
    session_id bigint;
    first_innings bigint;
BEGIN
    INSERT INTO teams(name, short_name) VALUES ('India','IND') RETURNING id INTO home;
    INSERT INTO teams(name, short_name) VALUES ('Australia','AUS') RETURNING id INTO away;
    WITH squad AS (
        INSERT INTO players(name, role)
        SELECT team || ' ' || n, CASE WHEN n = 1 THEN 'WICKET_KEEPER' WHEN n <= 5 THEN 'BATTER'
            WHEN n <= 7 THEN 'ALL_ROUNDER' ELSE 'BOWLER' END
        FROM (VALUES ('IND'),('AUS')) t(team) CROSS JOIN generate_series(1,11) n
        RETURNING id, name
    )
    INSERT INTO team_players SELECT CASE WHEN name LIKE 'IND %' THEN home ELSE away END, id FROM squad;
    INSERT INTO matches(public_id, home_team_id, away_team_id, format, overs_per_innings, status, is_demo)
        VALUES ('demo', home, away, 'T20', 20, 'live', true) RETURNING id INTO game;
    INSERT INTO match_runs(match_id, run_number, status, started_at)
        VALUES (game, 1, 'live', now()) RETURNING id INTO session_id;
    INSERT INTO innings(match_id, match_run_id, innings_number, batting_side, status, started_at)
        VALUES (game, session_id, 1, 'home', 'live', now()) RETURNING id INTO first_innings;
    INSERT INTO overs(innings_id, over_number) SELECT first_innings, generate_series(1,20);
END $$;
