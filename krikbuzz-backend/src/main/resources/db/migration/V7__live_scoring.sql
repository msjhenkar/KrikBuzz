ALTER TABLE innings
    ADD striker_id bigint REFERENCES players,
    ADD non_striker_id bigint REFERENCES players,
    ADD free_hit boolean NOT NULL DEFAULT false,
    ADD CHECK (striker_id <> non_striker_id);

-- Keep eligibility and the all-out threshold stable across roster edits.
CREATE TABLE match_squads (
    match_run_id bigint NOT NULL REFERENCES match_runs,
    team_id bigint NOT NULL REFERENCES teams,
    player_id bigint NOT NULL REFERENCES players,
    PRIMARY KEY (match_run_id, player_id)
);

CREATE INDEX balls_dismissed ON balls (dismissed_player_id) WHERE dismissed_player_id IS NOT NULL;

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
