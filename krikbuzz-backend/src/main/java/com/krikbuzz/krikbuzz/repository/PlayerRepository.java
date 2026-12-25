package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Player;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    @Query(value = """
            select p.* from players p join match_squads s on s.player_id = p.id
            where s.match_run_id = ?1 and s.team_id = ?2 order by p.name, p.id
            """, nativeQuery = true)
    List<Player> findSquad(Long runId, Long teamId);

    @Query("select p from Team t join t.players p where t.id = ?1 order by p.name, p.id")
    List<Player> findByTeamId(Long teamId);
}
