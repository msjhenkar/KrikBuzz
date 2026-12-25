ALTER TABLE innings ADD ball_limit integer CHECK (ball_limit > 0), ADD revised boolean NOT NULL DEFAULT false;
ALTER TABLE balls ADD free_hit_before boolean NOT NULL DEFAULT false;
-- Keep original deliveries immutable, including commentary references.
CREATE TABLE withdrawn_balls (
    ball_id bigint PRIMARY KEY REFERENCES balls,
    withdrawn_at timestamptz NOT NULL DEFAULT now()
);
CREATE VIEW active_balls AS SELECT b.* FROM balls b
WHERE NOT EXISTS (SELECT FROM withdrawn_balls w WHERE w.ball_id=b.id);


CREATE OR REPLACE VIEW scorecards AS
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
CREATE OR REPLACE VIEW over_scores AS
SELECT o.id AS over_id, coalesce(sum(b.bat_runs + b.extra_runs), 0) AS runs,
       count(b.dismissed_player_id) AS wickets, count(*) FILTER (WHERE b.is_legal) AS legal_balls
FROM overs o LEFT JOIN active_balls b ON b.over_id = o.id GROUP BY o.id;

CREATE OR REPLACE FUNCTION prepare_ball() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    current_innings bigint;
    current_match bigint;
    previous balls%ROWTYPE;
BEGIN
    SELECT i.id, i.match_id INTO STRICT current_innings, current_match
    FROM overs o JOIN innings i ON i.id = o.innings_id WHERE o.id = NEW.over_id;
    UPDATE matches SET last_seq = last_seq + 1 WHERE id = current_match
        RETURNING id, last_seq INTO NEW.match_id, NEW.seq;
    -- Physical positions are never reused after a correction.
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
CREATE OR REPLACE FUNCTION check_over_capacity() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF (SELECT count(*) FROM active_balls WHERE over_id = NEW.over_id AND is_legal) >= 6 THEN
        RAISE EXCEPTION 'Over already contains six legal deliveries';
    END IF;
    RETURN NEW;
END $$;
