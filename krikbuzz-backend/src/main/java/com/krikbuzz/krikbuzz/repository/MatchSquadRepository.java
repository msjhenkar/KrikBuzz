package com.krikbuzz.krikbuzz.repository;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MatchSquadRepository {
    private final JdbcTemplate jdbc;

    public void snapshot(Long run, Long home, Long away) {
        jdbc.update("""
                insert into match_squads(match_run_id,team_id,player_id)
                select ?,team_id,player_id from team_players where team_id in (?,?)
                """, run, home, away);
    }

    public List<Long> players(Long run, Long team) {
        return jdbc.queryForList("""
                select player_id from match_squads where match_run_id=? and team_id=?
                """, Long.class, run, team);
    }
}
