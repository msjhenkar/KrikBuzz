-- Replay cursors and cumulative scores depend on immutable history.
CREATE FUNCTION reject_ball_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Ball history is append-only';
END $$;
CREATE TRIGGER immutable_balls BEFORE UPDATE OR DELETE ON balls
    FOR EACH ROW EXECUTE FUNCTION reject_ball_change();

-- Also enforce the limit during bulk inserts, before AFTER triggers run.
CREATE FUNCTION check_over_capacity() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF (SELECT count(*) FROM balls WHERE over_id = NEW.over_id AND is_legal) >= 6 THEN
        RAISE EXCEPTION 'Over already contains six legal deliveries';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER verify_capacity BEFORE INSERT ON balls FOR EACH ROW EXECUTE FUNCTION check_over_capacity();

UPDATE overs o SET result_bucket = CASE WHEN s.runs <= 5 THEN '0-5'
    WHEN s.runs <= 10 THEN '6-10' ELSE '11+' END
FROM over_scores s WHERE s.over_id = o.id AND o.status = 'COMPLETED' AND o.result_bucket IS NULL;
