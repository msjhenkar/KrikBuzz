ALTER TABLE innings_summaries ADD COLUMN source text NOT NULL DEFAULT 'UNKNOWN';
ALTER TABLE live_innings_summaries ADD COLUMN source text NOT NULL DEFAULT 'UNKNOWN';
