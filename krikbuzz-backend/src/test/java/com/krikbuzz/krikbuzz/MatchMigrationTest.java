package com.krikbuzz.krikbuzz;

import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "KRIKBUZZ_AUTH_TEST_PORT", matches = "[0-9]+")
class MatchMigrationTest {
    @Test
    void baseliningPreservesExistingScoresAndContinuesTheMatch() {
        String schema = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
        var source = new DriverManagerDataSource(
                "jdbc:postgresql://127.0.0.1:" + System.getenv("KRIKBUZZ_AUTH_TEST_PORT")
                        + "/postgres?currentSchema=" + schema,
                System.getenv("SPRING_DATASOURCE_USERNAME"), System.getenv("SPRING_DATASOURCE_PASSWORD"));
        var db = new JdbcTemplate(source);
        Flyway.configure().dataSource(source).schemas(schema).target("6").load().migrate();
        String delivery = """
                insert into balls(over_id, striker_id, non_striker_id, bowler_id, bat_runs)
                select o.id, a.id, b.id, x.id, ? from overs o, players a, players b, players x
                where o.over_number=1 and a.name='IND 1' and b.name='IND 2' and x.name='AUS 1'
                """;
        db.update(delivery, 2);
        db.update(delivery.replace("bat_runs)", "bat_runs, withdrawn_at)")
                .replace("x.id, ?", "x.id, ?, now()"), 6);
        var existing = Flyway.configure().dataSource(source).schemas(schema)
                .table("baseline_history").baselineVersion("6").load();
        existing.baseline();
        assertEquals(6, existing.migrate().migrationsExecuted);
        var originalTeam = db.queryForObject("select batting_team_id from scorecards", Long.class);
        db.update("update matches set home_team_id=(select id from teams where short_name='ENG')");
        assertEquals(originalTeam, db.queryForObject("select batting_team_id from scorecards", Long.class));
        assertEquals(0, db.queryForObject("select count(*) from ai_daily_usage", Integer.class));
        existing.validate();
        assertEquals(77, db.queryForObject("select count(*) from team_players", Integer.class));
        delivery = delivery.replace("IND 1", "Rishabh Pant").replace("IND 2", "Rohit Sharma")
                .replace("AUS 1", "Josh Inglis");
        assertEquals(0, existing.migrate().migrationsExecuted);
        assertEquals(1, db.queryForObject("select count(*) from matches", Integer.class));
        db.update(delivery, 1);
        assertEquals(3, db.queryForObject("select runs from scorecards", Integer.class));
        assertEquals(3, db.queryForObject("select score_after from balls where seq=3", Integer.class));
        assertEquals(2, db.queryForObject("select count(*) from active_balls", Integer.class));
        assertEquals(3, db.queryForObject("select count(*) from commentaries", Integer.class));
        assertThrows(org.springframework.dao.DataAccessException.class,
                () -> db.update("update balls set bat_runs=0 where seq=1"));
    }
}
