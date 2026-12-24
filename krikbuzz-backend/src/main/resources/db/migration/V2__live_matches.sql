ALTER TABLE users
    ADD role text NOT NULL DEFAULT 'FAN' CHECK (role IN ('FAN','ADMIN')),
    ADD updated_at timestamptz NOT NULL DEFAULT now();
ALTER TABLE teams ADD short_name varchar(10) UNIQUE, ADD logo_url text,
    ADD created_at timestamptz NOT NULL DEFAULT now();
ALTER TABLE players ADD role text CHECK (role IN ('BATTER','BOWLER','ALL_ROUNDER','WICKET_KEEPER')),
    ADD created_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE matches
    ADD public_id varchar(50) NOT NULL DEFAULT gen_random_uuid()::text UNIQUE,
    ADD format text,
    ADD is_demo boolean NOT NULL DEFAULT false,
    ADD last_seq bigint NOT NULL DEFAULT 0 CHECK (last_seq >= 0),
    ADD created_at timestamptz NOT NULL DEFAULT now();
UPDATE matches SET public_id = id::text;

CREATE TABLE match_runs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    match_id bigint NOT NULL REFERENCES matches,
    run_number bigint NOT NULL CHECK (run_number > 0),
    status text NOT NULL CHECK (status IN ('scheduled','live','completed','abandoned')),
    winner_team_id bigint REFERENCES teams,
    started_at timestamptz,
    ended_at timestamptz,
    UNIQUE (match_id, run_number),
    UNIQUE (match_id, id),
    CHECK (ended_at >= started_at)
);
CREATE UNIQUE INDEX one_live_run ON match_runs(match_id) WHERE status = 'live';
INSERT INTO match_runs(match_id, run_number, status, started_at)
SELECT id, 1, status, starts_at FROM matches;

ALTER TABLE innings DROP CONSTRAINT innings_match_id_innings_number_key,
    ADD match_run_id bigint,
    ADD target integer CHECK (target > 0),
    ADD status text NOT NULL DEFAULT 'upcoming' CHECK (status IN ('upcoming','live','completed')),
    ADD started_at timestamptz, ADD ended_at timestamptz;
UPDATE innings i SET match_run_id = r.id FROM match_runs r WHERE r.match_id = i.match_id;
ALTER TABLE innings ALTER match_run_id SET NOT NULL,
    ADD FOREIGN KEY (match_id, match_run_id) REFERENCES match_runs(match_id, id),
    ADD UNIQUE (match_run_id, innings_number);

ALTER TABLE overs ADD bowler_id bigint REFERENCES players,
    ADD status text NOT NULL DEFAULT 'UPCOMING' CHECK (status IN ('UPCOMING','IN_PROGRESS','COMPLETED')),
    ADD result_bucket text CHECK (result_bucket IN ('0-5','6-10','11+')),
    ADD started_at timestamptz, ADD completed_at timestamptz;

-- PostgreSQL keeps the V1 scorecards view bound to the renamed table.
ALTER TABLE deliveries RENAME TO balls;
ALTER TABLE balls ADD match_id bigint REFERENCES matches, ADD seq bigint,
    ADD wicket_type text CHECK (wicket_type IS NULL OR dismissed_player_id IS NOT NULL),
    ADD created_at timestamptz NOT NULL DEFAULT now(),
    ADD is_legal boolean GENERATED ALWAYS AS (wides = 0 AND no_balls = 0) STORED,
    ADD extra_runs integer GENERATED ALWAYS AS (wides + no_balls + byes + leg_byes + penalty_runs) STORED,
    ADD score_after bigint, ADD wickets_after bigint, ADD legal_balls_after bigint;

WITH history AS (
    SELECT b.id, i.match_id,
        row_number() OVER (PARTITION BY i.match_id ORDER BY i.innings_number, o.over_number, b.sequence_number) AS seq,
        sum(b.bat_runs + b.extra_runs) OVER deliveries AS runs,
        count(b.dismissed_player_id) OVER deliveries AS wickets,
        count(*) FILTER (WHERE b.is_legal) OVER deliveries AS legal
    FROM balls b JOIN overs o ON o.id = b.over_id JOIN innings i ON i.id = o.innings_id
    WINDOW deliveries AS (PARTITION BY i.id ORDER BY o.over_number, b.sequence_number)
)
UPDATE balls b SET match_id = h.match_id, seq = h.seq, score_after = h.runs,
    wickets_after = h.wickets, legal_balls_after = h.legal FROM history h WHERE b.id = h.id;
ALTER TABLE balls ALTER match_id SET NOT NULL, ALTER seq SET NOT NULL,
    ALTER score_after SET NOT NULL, ALTER wickets_after SET NOT NULL,
    ALTER legal_balls_after SET NOT NULL, ADD UNIQUE (match_id, seq);
UPDATE matches m SET last_seq = (SELECT count(*) FROM balls WHERE match_id = m.id);
CREATE INDEX balls_striker ON balls(striker_id);
CREATE INDEX balls_bowler ON balls(bowler_id);

CREATE VIEW over_scores AS
SELECT o.id AS over_id, coalesce(sum(b.bat_runs + b.extra_runs), 0) AS runs,
       count(b.dismissed_player_id) AS wickets, count(*) FILTER (WHERE b.is_legal) AS legal_balls
FROM overs o LEFT JOIN balls b ON b.over_id = o.id GROUP BY o.id;

UPDATE overs o SET status = CASE WHEN s.legal_balls >= 6 OR m.status = 'completed'
    THEN 'COMPLETED' ELSE 'IN_PROGRESS' END
FROM over_scores s, innings i, matches m
WHERE s.over_id = o.id AND i.id = o.innings_id AND m.id = i.match_id
    AND EXISTS (SELECT FROM balls WHERE over_id = o.id);
UPDATE innings i SET status = CASE WHEN m.status = 'completed' THEN 'completed' ELSE 'live' END
FROM matches m WHERE m.id = i.match_id AND EXISTS
    (SELECT FROM overs WHERE innings_id = i.id AND status <> 'UPCOMING');

-- The match row serializes sequence allocation across simulator instances.
CREATE FUNCTION prepare_ball() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    current_innings bigint;
    current_match bigint;
    previous balls%ROWTYPE;
BEGIN
    SELECT i.id, i.match_id INTO STRICT current_innings, current_match
    FROM overs o JOIN innings i ON i.id = o.innings_id WHERE o.id = NEW.over_id;
    UPDATE matches SET last_seq = last_seq + 1 WHERE id = current_match
        RETURNING id, last_seq INTO NEW.match_id, NEW.seq;
    UPDATE overs SET status = 'IN_PROGRESS', started_at = coalesce(started_at, now()),
        bowler_id = coalesce(bowler_id, NEW.bowler_id)
        WHERE id = NEW.over_id AND status <> 'COMPLETED';
    IF NOT FOUND THEN RAISE EXCEPTION 'Over already completed'; END IF;
    UPDATE innings SET status = 'live', started_at = coalesce(started_at, now())
        WHERE id = current_innings AND status <> 'completed';
    IF NOT FOUND THEN RAISE EXCEPTION 'Innings already completed'; END IF;

    SELECT b.* INTO previous FROM balls b JOIN overs o ON o.id = b.over_id
    WHERE b.match_id = current_match AND o.innings_id = current_innings ORDER BY b.seq DESC LIMIT 1;
    NEW.score_after := coalesce(previous.score_after, 0) + NEW.bat_runs + NEW.wides
        + NEW.no_balls + NEW.byes + NEW.leg_byes + NEW.penalty_runs;
    NEW.wickets_after := coalesce(previous.wickets_after, 0) + (NEW.dismissed_player_id IS NOT NULL)::int;
    NEW.legal_balls_after := coalesce(previous.legal_balls_after, 0) + (NEW.wides = 0 AND NEW.no_balls = 0)::int;
    RETURN NEW;
END $$;
CREATE TRIGGER prepare_ball BEFORE INSERT ON balls FOR EACH ROW EXECUTE FUNCTION prepare_ball();
