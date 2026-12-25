CREATE TABLE teams (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name text NOT NULL CHECK (btrim(name) <> ''),
    short_name varchar(10) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_teams_name_length CHECK (char_length(btrim(name)) BETWEEN 2 AND 100),
    CONSTRAINT chk_teams_short_name_format CHECK (short_name ~ '^[A-Za-z0-9]{2,10}$')
);

CREATE UNIQUE INDEX ux_teams_short_name_upper ON teams (upper(short_name));

CREATE TABLE players (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name text NOT NULL CHECK (btrim(name) <> ''),
    role text CHECK (role IN ('BATTER','BOWLER','ALL_ROUNDER','WICKET_KEEPER')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE team_players (
    team_id bigint REFERENCES teams,
    player_id bigint REFERENCES players,
    PRIMARY KEY (team_id, player_id)
);
CREATE INDEX team_players_player ON team_players (player_id);

CREATE TABLE matches (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id varchar(50) NOT NULL DEFAULT gen_random_uuid()::text UNIQUE,
    home_team_id bigint NOT NULL REFERENCES teams,
    away_team_id bigint NOT NULL REFERENCES teams,
    starts_at timestamptz,
    format text,
    is_demo boolean NOT NULL DEFAULT false,
    last_seq bigint NOT NULL DEFAULT 0 CHECK (last_seq >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    overs_per_innings integer CHECK (overs_per_innings > 0),
    status text NOT NULL DEFAULT 'scheduled'
        CHECK (status IN ('scheduled', 'live', 'completed', 'abandoned')),
    CHECK (home_team_id <> away_team_id)
);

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

CREATE TABLE match_squads (
    match_run_id bigint NOT NULL REFERENCES match_runs,
    team_id bigint NOT NULL REFERENCES teams,
    player_id bigint NOT NULL REFERENCES players,
    PRIMARY KEY (match_run_id, player_id)
);
