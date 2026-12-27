CREATE TEMP TABLE seed_roster (
    code text, slot integer, name text UNIQUE, role text,
    PRIMARY KEY (code, slot)
) ON COMMIT DROP;

INSERT INTO seed_roster VALUES
    ('IND', 1, 'Rishabh Pant', 'WICKET_KEEPER'),
    ('IND', 2, 'Rohit Sharma', 'BATTER'),
    ('IND', 3, 'Virat Kohli', 'BATTER'),
    ('IND', 4, 'Shubman Gill', 'BATTER'),
    ('IND', 5, 'Suryakumar Yadav', 'BATTER'),
    ('IND', 6, 'Hardik Pandya', 'ALL_ROUNDER'),
    ('IND', 7, 'Ravindra Jadeja', 'ALL_ROUNDER'),
    ('IND', 8, 'Jasprit Bumrah', 'BOWLER'),
    ('IND', 9, 'Mohammed Shami', 'BOWLER'),
    ('IND', 10, 'Kuldeep Yadav', 'BOWLER'),
    ('IND', 11, 'Mohammed Siraj', 'BOWLER'),
    ('AUS', 1, 'Josh Inglis', 'WICKET_KEEPER'),
    ('AUS', 2, 'Travis Head', 'BATTER'),
    ('AUS', 3, 'David Warner', 'BATTER'),
    ('AUS', 4, 'Steve Smith', 'BATTER'),
    ('AUS', 5, 'Tim David', 'BATTER'),
    ('AUS', 6, 'Glenn Maxwell', 'ALL_ROUNDER'),
    ('AUS', 7, 'Marcus Stoinis', 'ALL_ROUNDER'),
    ('AUS', 8, 'Pat Cummins', 'BOWLER'),
    ('AUS', 9, 'Mitchell Starc', 'BOWLER'),
    ('AUS', 10, 'Josh Hazlewood', 'BOWLER'),
    ('AUS', 11, 'Adam Zampa', 'BOWLER'),
    ('ENG', 1, 'Phil Salt', 'WICKET_KEEPER'),
    ('ENG', 2, 'Jos Buttler', 'BATTER'),
    ('ENG', 3, 'Harry Brook', 'BATTER'),
    ('ENG', 4, 'Ben Duckett', 'BATTER'),
    ('ENG', 5, 'Liam Livingstone', 'ALL_ROUNDER'),
    ('ENG', 6, 'Sam Curran', 'ALL_ROUNDER'),
    ('ENG', 7, 'Will Jacks', 'ALL_ROUNDER'),
    ('ENG', 8, 'Jofra Archer', 'BOWLER'),
    ('ENG', 9, 'Adil Rashid', 'BOWLER'),
    ('ENG', 10, 'Mark Wood', 'BOWLER'),
    ('ENG', 11, 'Reece Topley', 'BOWLER'),
    ('NZ', 1, 'Devon Conway', 'WICKET_KEEPER'),
    ('NZ', 2, 'Finn Allen', 'BATTER'),
    ('NZ', 3, 'Kane Williamson', 'BATTER'),
    ('NZ', 4, 'Daryl Mitchell', 'BATTER'),
    ('NZ', 5, 'Glenn Phillips', 'ALL_ROUNDER'),
    ('NZ', 6, 'Rachin Ravindra', 'ALL_ROUNDER'),
    ('NZ', 7, 'Mitchell Santner', 'ALL_ROUNDER'),
    ('NZ', 8, 'Matt Henry', 'BOWLER'),
    ('NZ', 9, 'Lockie Ferguson', 'BOWLER'),
    ('NZ', 10, 'Ish Sodhi', 'BOWLER'),
    ('NZ', 11, 'Trent Boult', 'BOWLER'),
    ('SA', 1, 'Quinton de Kock', 'WICKET_KEEPER'),
    ('SA', 2, 'Reeza Hendricks', 'BATTER'),
    ('SA', 3, 'Aiden Markram', 'BATTER'),
    ('SA', 4, 'David Miller', 'BATTER'),
    ('SA', 5, 'Tristan Stubbs', 'BATTER'),
    ('SA', 6, 'Marco Jansen', 'ALL_ROUNDER'),
    ('SA', 7, 'Wiaan Mulder', 'ALL_ROUNDER'),
    ('SA', 8, 'Kagiso Rabada', 'BOWLER'),
    ('SA', 9, 'Anrich Nortje', 'BOWLER'),
    ('SA', 10, 'Keshav Maharaj', 'BOWLER'),
    ('SA', 11, 'Tabraiz Shamsi', 'BOWLER'),
    ('PAK', 1, 'Mohammad Rizwan', 'WICKET_KEEPER'),
    ('PAK', 2, 'Babar Azam', 'BATTER'),
    ('PAK', 3, 'Fakhar Zaman', 'BATTER'),
    ('PAK', 4, 'Saim Ayub', 'BATTER'),
    ('PAK', 5, 'Salman Ali Agha', 'ALL_ROUNDER'),
    ('PAK', 6, 'Shadab Khan', 'ALL_ROUNDER'),
    ('PAK', 7, 'Mohammad Nawaz', 'ALL_ROUNDER'),
    ('PAK', 8, 'Shaheen Shah Afridi', 'BOWLER'),
    ('PAK', 9, 'Naseem Shah', 'BOWLER'),
    ('PAK', 10, 'Haris Rauf', 'BOWLER'),
    ('PAK', 11, 'Abrar Ahmed', 'BOWLER'),
    ('SL', 1, 'Kusal Mendis', 'WICKET_KEEPER'),
    ('SL', 2, 'Pathum Nissanka', 'BATTER'),
    ('SL', 3, 'Charith Asalanka', 'BATTER'),
    ('SL', 4, 'Avishka Fernando', 'BATTER'),
    ('SL', 5, 'Kamindu Mendis', 'BATTER'),
    ('SL', 6, 'Wanindu Hasaranga', 'ALL_ROUNDER'),
    ('SL', 7, 'Dasun Shanaka', 'ALL_ROUNDER'),
    ('SL', 8, 'Maheesh Theekshana', 'BOWLER'),
    ('SL', 9, 'Matheesha Pathirana', 'BOWLER'),
    ('SL', 10, 'Dilshan Madushanka', 'BOWLER'),
    ('SL', 11, 'Nuwan Thushara', 'BOWLER');

-- Preserve player IDs referenced by deliveries and match squads.
UPDATE players p SET name = r.name
FROM seed_roster r
JOIN teams t ON upper(t.short_name) = r.code
JOIN team_players tp ON tp.team_id = t.id
WHERE r.code IN ('IND', 'AUS') AND tp.player_id = p.id
  AND p.name = r.code || ' ' || r.slot;

WITH added AS (
    INSERT INTO players (name, role)
    SELECT name, role FROM seed_roster
    WHERE code NOT IN ('IND', 'AUS')
    ORDER BY code, slot
    RETURNING id, name
)
INSERT INTO team_players (team_id, player_id)
SELECT t.id, a.id FROM added a
JOIN seed_roster r ON r.name = a.name
JOIN teams t ON upper(t.short_name) = r.code;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM seed_roster r
        WHERE NOT EXISTS (
            SELECT 1 FROM teams t
            JOIN team_players tp ON tp.team_id = t.id
            JOIN players p ON p.id = tp.player_id
            WHERE upper(t.short_name) = r.code AND p.name = r.name AND p.role = r.role
        )
    ) THEN
        RAISE EXCEPTION 'Incomplete team roster';
    END IF;
END $$;
