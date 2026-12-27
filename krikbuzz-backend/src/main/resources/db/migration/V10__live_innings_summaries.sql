CREATE TABLE live_innings_summaries (
    ball_id bigint PRIMARY KEY REFERENCES balls(id) ON DELETE CASCADE,
    summary text NOT NULL
);
