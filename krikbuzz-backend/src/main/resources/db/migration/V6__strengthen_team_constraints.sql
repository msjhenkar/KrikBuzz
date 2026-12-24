-- 1. Make short name mandatory
ALTER TABLE teams
    ALTER COLUMN short_name SET NOT NULL;

-- 2. Enforce team name length
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_teams_name_length'
        AND conrelid = 'teams'::regclass
    ) THEN
        ALTER TABLE teams
            ADD CONSTRAINT chk_teams_name_length
            CHECK (char_length(btrim(name)) BETWEEN 2 AND 100);
    END IF;
END $$;

-- 3. Enforce short name format
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_teams_short_name_format'
        AND conrelid = 'teams'::regclass
    ) THEN
        ALTER TABLE teams
            ADD CONSTRAINT chk_teams_short_name_format
            CHECK (short_name ~ '^[A-Za-z0-9]{2,10}$');
    END IF;
END $$;

-- 4. Create case-insensitive unique index
CREATE UNIQUE INDEX IF NOT EXISTS ux_teams_short_name_upper
ON teams (UPPER(short_name));

-- 5. Remove redundant case-sensitive unique constraint
ALTER TABLE teams
    DROP CONSTRAINT IF EXISTS teams_short_name_key;

-- 6. Enforce logo URL length
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_teams_logo_url_length'
        AND conrelid = 'teams'::regclass
    ) THEN
        ALTER TABLE teams
            ADD CONSTRAINT chk_teams_logo_url_length
            CHECK (
                logo_url IS NULL
                OR char_length(logo_url) <= 2048
            );
    END IF;
END $$;