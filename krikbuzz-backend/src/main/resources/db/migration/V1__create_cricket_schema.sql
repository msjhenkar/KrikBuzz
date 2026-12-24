CREATE TABLE users (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email text NOT NULL CHECK (btrim(email) <> ''),
    display_name text NOT NULL CHECK (btrim(display_name) <> ''),
    password_hash text NOT NULL CHECK (password_hash <> ''),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX users_email_lower ON users (lower(btrim(email)));

CREATE TABLE teams (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name text NOT NULL CHECK (btrim(name) <> ''),
    manager_id bigint REFERENCES users
);

CREATE TABLE players (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name text NOT NULL CHECK (btrim(name) <> '')
);

CREATE TABLE team_players (
    team_id bigint REFERENCES teams,
    player_id bigint REFERENCES players,
    PRIMARY KEY (team_id, player_id)
);
CREATE INDEX team_players_player ON team_players (player_id);

CREATE TABLE tournaments (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name text NOT NULL CHECK (btrim(name) <> ''),
    starts_on date,
    ends_on date,
    CHECK (ends_on >= starts_on)
);

CREATE TABLE matches (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tournament_id bigint REFERENCES tournaments,
    home_team_id bigint NOT NULL REFERENCES teams,
    away_team_id bigint NOT NULL REFERENCES teams,
    starts_at timestamptz,
    venue text,
    overs_per_innings integer CHECK (overs_per_innings > 0),
    status text NOT NULL DEFAULT 'scheduled'
        CHECK (status IN ('scheduled', 'live', 'completed', 'abandoned')),
    CHECK (home_team_id <> away_team_id)
);
CREATE INDEX matches_tournament ON matches (tournament_id, starts_at);

-- Derive the batting team from the match so a third team cannot bat.
CREATE TABLE innings (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    match_id bigint NOT NULL REFERENCES matches,
    innings_number integer NOT NULL CHECK (innings_number > 0),
    batting_side text NOT NULL CHECK (batting_side IN ('home', 'away')),
    UNIQUE (match_id, innings_number)
);

CREATE TABLE overs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    innings_id bigint NOT NULL REFERENCES innings,
    over_number integer NOT NULL CHECK (over_number > 0),
    UNIQUE (innings_id, over_number)
);

CREATE TABLE deliveries (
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
    UNIQUE (over_id, sequence_number),
    CHECK (striker_id <> non_striker_id AND bowler_id NOT IN (striker_id, non_striker_id)),
    CHECK (dismissed_player_id IN (striker_id, non_striker_id)),
    CHECK (wides = 0 OR (no_balls = 0 AND bat_runs = 0 AND byes = 0 AND leg_byes = 0)),
    CHECK (bat_runs = 0 OR (byes = 0 AND leg_byes = 0)),
    CHECK (byes = 0 OR leg_byes = 0)
);

CREATE VIEW scorecards AS
SELECT i.id AS innings_id, i.match_id, i.innings_number,
       CASE i.batting_side WHEN 'home' THEN m.home_team_id ELSE m.away_team_id END AS batting_team_id,
       coalesce(sum(d.bat_runs + d.wides + d.no_balls + d.byes + d.leg_byes + d.penalty_runs), 0) AS runs,
       count(d.dismissed_player_id) AS wickets,
       count(d.id) FILTER (WHERE d.wides = 0 AND d.no_balls = 0) AS legal_balls
FROM innings i
JOIN matches m ON m.id = i.match_id
LEFT JOIN overs o ON o.innings_id = i.id
LEFT JOIN deliveries d ON d.over_id = o.id
GROUP BY i.id, m.id;
