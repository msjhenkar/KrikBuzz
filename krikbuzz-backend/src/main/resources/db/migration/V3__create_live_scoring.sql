CREATE TABLE innings (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    match_id bigint NOT NULL REFERENCES matches,
    innings_number integer NOT NULL CHECK (innings_number > 0),
    batting_side text NOT NULL CHECK (batting_side IN ('home', 'away')),
    match_run_id bigint NOT NULL,
    target integer CHECK (target > 0),
    status text NOT NULL DEFAULT 'upcoming' CHECK (status IN ('upcoming','live','completed')),
    started_at timestamptz, ended_at timestamptz,
    striker_id bigint REFERENCES players,
    non_striker_id bigint REFERENCES players,
    free_hit boolean NOT NULL DEFAULT false,
    CHECK (striker_id <> non_striker_id),
    ball_limit integer CHECK (ball_limit > 0),
    FOREIGN KEY (match_id, match_run_id) REFERENCES match_runs(match_id, id),
    UNIQUE (match_run_id, innings_number)
);

CREATE TABLE overs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    innings_id bigint NOT NULL REFERENCES innings,
    over_number integer NOT NULL CHECK (over_number > 0),
    bowler_id bigint REFERENCES players,
    status text NOT NULL DEFAULT 'UPCOMING' CHECK (status IN ('UPCOMING','IN_PROGRESS','COMPLETED')),
    result_bucket text CHECK (result_bucket IN ('0-5','6-10','11+')),
    started_at timestamptz, completed_at timestamptz,
    UNIQUE (innings_id, over_number)
);

CREATE TABLE balls (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    over_id bigint NOT NULL REFERENCES overs,
    sequence_number integer NOT NULL CHECK (sequence_number > 0),
    striker_id bigint NOT NULL REFERENCES players,
    non_striker_id bigint NOT NULL REFERENCES players,
    bowler_id bigint NOT NULL REFERENCES players,
    bat_runs integer NOT NULL DEFAULT 0 CHECK (bat_runs >= 0),
    wides integer NOT NULL DEFAULT 0 CHECK (wides >= 0),
    no_balls integer NOT NULL DEFAULT 0 CHECK (no_balls >= 0),
    byes integer NOT NULL DEFAULT 0 CHECK (byes >= 0),
    leg_byes integer NOT NULL DEFAULT 0 CHECK (leg_byes >= 0),
    penalty_runs integer NOT NULL DEFAULT 0 CHECK (penalty_runs >= 0),
    dismissed_player_id bigint REFERENCES players,
    match_id bigint NOT NULL REFERENCES matches,
    seq bigint NOT NULL,
    wicket_type text CHECK (wicket_type IS NULL OR dismissed_player_id IS NOT NULL),
    created_at timestamptz NOT NULL DEFAULT now(),
    is_legal boolean GENERATED ALWAYS AS (wides = 0 AND no_balls = 0) STORED,
    extra_runs integer GENERATED ALWAYS AS (wides + no_balls + byes + leg_byes + penalty_runs) STORED,
    score_after bigint NOT NULL,
    wickets_after bigint NOT NULL,
    legal_balls_after bigint NOT NULL,
    withdrawn_at timestamptz,
    UNIQUE (match_id, seq),
    UNIQUE (over_id, sequence_number),
    CHECK (striker_id <> non_striker_id AND bowler_id NOT IN (striker_id, non_striker_id)),
    CHECK (dismissed_player_id IN (striker_id, non_striker_id)),
    CHECK (wides = 0 OR (no_balls = 0 AND bat_runs = 0 AND byes = 0 AND leg_byes = 0)),
    CHECK (bat_runs = 0 OR (byes = 0 AND leg_byes = 0)),
    CHECK (byes = 0 OR leg_byes = 0)
);

CREATE INDEX balls_striker ON balls(striker_id);
CREATE INDEX balls_bowler ON balls(bowler_id);
CREATE INDEX balls_dismissed ON balls (dismissed_player_id) WHERE dismissed_player_id IS NOT NULL;

CREATE VIEW active_balls AS SELECT * FROM balls WHERE withdrawn_at IS NULL;

CREATE VIEW scorecards AS
SELECT i.id AS innings_id, i.match_id, i.innings_number,
       CASE i.batting_side WHEN 'home' THEN m.home_team_id ELSE m.away_team_id END AS batting_team_id,
       coalesce(sum(d.bat_runs + d.wides + d.no_balls + d.byes + d.leg_byes + d.penalty_runs), 0) AS runs,
       count(d.dismissed_player_id) AS wickets,
       count(d.id) FILTER (WHERE d.wides = 0 AND d.no_balls = 0) AS legal_balls
FROM innings i
JOIN matches m ON m.id = i.match_id
LEFT JOIN overs o ON o.innings_id = i.id
LEFT JOIN active_balls d ON d.over_id = o.id
GROUP BY i.id, m.id;
CREATE VIEW over_scores AS
SELECT o.id AS over_id, coalesce(sum(b.bat_runs + b.extra_runs), 0) AS runs,
       count(b.dismissed_player_id) AS wickets, count(*) FILTER (WHERE b.is_legal) AS legal_balls
FROM overs o LEFT JOIN active_balls b ON b.over_id = o.id GROUP BY o.id;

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
    SELECT coalesce(max(sequence_number),0)+1 INTO NEW.sequence_number FROM balls WHERE over_id=NEW.over_id;
    UPDATE overs SET status = 'IN_PROGRESS', started_at = coalesce(started_at, now()),
        bowler_id = coalesce(bowler_id, NEW.bowler_id)
        WHERE id = NEW.over_id AND status <> 'COMPLETED';
    IF NOT FOUND THEN RAISE EXCEPTION 'Over already completed'; END IF;
    UPDATE innings SET status = 'live', started_at = coalesce(started_at, now())
        WHERE id = current_innings AND status <> 'completed';
    IF NOT FOUND THEN RAISE EXCEPTION 'Innings already completed'; END IF;

    SELECT b.* INTO previous FROM active_balls b JOIN overs o ON o.id = b.over_id
    WHERE b.match_id = current_match AND o.innings_id = current_innings ORDER BY b.seq DESC LIMIT 1;
    NEW.score_after := coalesce(previous.score_after, 0) + NEW.bat_runs + NEW.wides
        + NEW.no_balls + NEW.byes + NEW.leg_byes + NEW.penalty_runs;
    NEW.wickets_after := coalesce(previous.wickets_after, 0) + (NEW.dismissed_player_id IS NOT NULL)::int;
    NEW.legal_balls_after := coalesce(previous.legal_balls_after, 0) + (NEW.wides = 0 AND NEW.no_balls = 0)::int;
    RETURN NEW;
END $$;
CREATE FUNCTION check_over_capacity() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF (SELECT count(*) FROM active_balls WHERE over_id = NEW.over_id AND is_legal) >= 6 THEN
        RAISE EXCEPTION 'Over already contains six legal deliveries';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER prepare_ball BEFORE INSERT ON balls FOR EACH ROW EXECUTE FUNCTION prepare_ball();
CREATE TRIGGER verify_capacity BEFORE INSERT ON balls FOR EACH ROW EXECUTE FUNCTION check_over_capacity();

-- Replay cursors and cumulative scores depend on immutable history.
CREATE FUNCTION reject_ball_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Ball history is append-only';
END $$;
CREATE TRIGGER immutable_balls BEFORE UPDATE OR DELETE ON balls
    FOR EACH ROW EXECUTE FUNCTION reject_ball_change();

-- A chase, all-out or abandonment can end an innings before the sixth legal ball.
CREATE FUNCTION close_partial_over() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    UPDATE overs o SET status = 'COMPLETED', completed_at = NEW.ended_at,
        result_bucket = CASE WHEN s.runs <= 5 THEN '0-5' WHEN s.runs <= 10 THEN '6-10' ELSE '11+' END
    FROM over_scores s
    WHERE o.innings_id = NEW.id AND o.status = 'IN_PROGRESS' AND s.over_id = o.id;
    RETURN NEW;
END $$;
CREATE TRIGGER close_partial_over AFTER UPDATE OF status ON innings
    FOR EACH ROW WHEN (OLD.status <> 'completed' AND NEW.status = 'completed')
    EXECUTE FUNCTION close_partial_over();
