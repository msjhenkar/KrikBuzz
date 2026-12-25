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
