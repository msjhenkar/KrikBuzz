package com.krikbuzz.krikbuzz;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class ScorecardTests {
    @Autowired
    JdbcTemplate db;

    private long insert(String sql, Object... args) {
        return db.queryForObject(sql + " returning id", Long.class, args);
    }

    @Test
    void countsRunsAndWicketsButExcludesWidesAndNoBallsFromLegalBalls() {
        long home = insert("insert into teams(name, short_name) values ('Home', 'HOME')");
        long away = insert("insert into teams(name, short_name) values ('Away', 'AWAY')");
        long match = insert("insert into matches(home_team_id, away_team_id) values (?, ?)", home, away);
        long run = insert("insert into match_runs(match_id, run_number, status) values (?, 1, 'live')", match);
        long innings = insert("insert into innings(match_id, match_run_id, innings_number, batting_side) values (?, ?, 1, 'away')", match, run);
        String score = "select runs, wickets, legal_balls, batting_team_id from scorecards where innings_id = ?";
        assertEquals(0L, db.queryForMap(score, innings).get("runs"));

        long over = insert("insert into overs(innings_id, over_number) values (?, 1)", innings);
        long striker = insert("insert into players(name) values ('Striker')");
        long partner = insert("insert into players(name) values ('Partner')");
        long bowler = insert("insert into players(name) values ('Bowler')");
        db.update("""
                insert into balls(over_id, striker_id, non_striker_id, bowler_id,
                                       sequence_number, wides, no_balls, bat_runs, dismissed_player_id)
                values (?, ?, ?, ?, 1, 1, 0, 0, null),
                       (?, ?, ?, ?, 2, 0, 1, 4, null),
                       (?, ?, ?, ?, 3, 0, 0, 0, ?)
                """, over, striker, partner, bowler, over, striker, partner, bowler,
                over, striker, partner, bowler, striker);
        var row = db.queryForMap(score, innings);
        assertEquals(away, row.get("batting_team_id"));
        assertEquals(6L, row.get("runs"));
        assertEquals(1L, row.get("wickets"));
        assertEquals(1L, row.get("legal_balls"));
    }
}
