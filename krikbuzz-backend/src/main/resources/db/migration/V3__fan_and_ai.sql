CREATE TABLE predictions (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users,
    over_id bigint NOT NULL REFERENCES overs,
    bucket text NOT NULL CHECK (bucket IN ('0-5','6-10','11+')),
    points smallint CHECK (points IN (0,3,10)),
    created_at timestamptz NOT NULL DEFAULT now(),
    scored_at timestamptz,
    UNIQUE (user_id, over_id),
    CHECK ((points IS NULL) = (scored_at IS NULL))
);
CREATE INDEX predictions_over ON predictions(over_id);
CREATE FUNCTION check_prediction() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND (NEW.user_id, NEW.over_id) IS DISTINCT FROM (OLD.user_id, OLD.over_id)
        THEN RAISE EXCEPTION 'Prediction identity cannot change'; END IF;
    PERFORM FROM overs WHERE id = NEW.over_id AND status = 'UPCOMING' FOR SHARE;
    IF NOT FOUND THEN RAISE EXCEPTION 'Predictions locked'; END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER check_prediction BEFORE INSERT OR UPDATE OF user_id, over_id, bucket
    ON predictions FOR EACH ROW EXECUTE FUNCTION check_prediction();

CREATE TABLE match_leaderboard (
    match_run_id bigint REFERENCES match_runs,
    user_id bigint REFERENCES users,
    total_points integer NOT NULL DEFAULT 0 CHECK (total_points >= 0),
    total_predictions integer NOT NULL DEFAULT 0 CHECK (total_predictions >= 0),
    correct_predictions integer NOT NULL DEFAULT 0 CHECK (correct_predictions BETWEEN 0 AND total_predictions),
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (match_run_id, user_id)
);
CREATE INDEX leaderboard_ranking ON match_leaderboard(match_run_id, total_points DESC, correct_predictions DESC);

CREATE TABLE chat_messages (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    match_id bigint NOT NULL REFERENCES matches,
    user_id bigint NOT NULL REFERENCES users,
    message varchar(500) NOT NULL CHECK (btrim(message) <> ''),
    moderation_status text NOT NULL DEFAULT 'APPROVED' CHECK (moderation_status IN ('APPROVED','BLOCKED','PENDING')),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX chat_recent ON chat_messages(match_id, created_at DESC, id DESC);

CREATE TABLE commentaries (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ball_id bigint NOT NULL UNIQUE REFERENCES balls,
    commentary text,
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','PROCESSING','COMPLETED','FAILED')),
    retry_count integer NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK (status <> 'COMPLETED' OR commentary IS NOT NULL)
);
CREATE INDEX commentary_pending ON commentaries(created_at) WHERE status = 'PENDING';
INSERT INTO commentaries(ball_id) SELECT id FROM balls;

CREATE FUNCTION after_ball() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO commentaries(ball_id) VALUES (NEW.id);
    IF NEW.is_legal AND NEW.legal_balls_after % 6 = 0 THEN
        UPDATE overs SET status = 'COMPLETED', completed_at = now(),
            result_bucket = CASE WHEN s.runs <= 5 THEN '0-5' WHEN s.runs <= 10 THEN '6-10' ELSE '11+' END
        FROM over_scores s WHERE overs.id = NEW.over_id AND s.over_id = overs.id;
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER after_ball AFTER INSERT ON balls FOR EACH ROW EXECUTE FUNCTION after_ball();

CREATE TABLE innings_summaries (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    innings_id bigint NOT NULL UNIQUE REFERENCES innings,
    summary text NOT NULL,
    highlights jsonb NOT NULL CHECK (jsonb_typeof(highlights) = 'array' AND jsonb_array_length(highlights) = 3),
    created_at timestamptz NOT NULL DEFAULT now()
);
