package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Player;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    @Query(value = """
            select p.* from players p join match_squads s on s.player_id = p.id
            where s.match_run_id = ?1 and s.team_id = ?2 order by p.name, p.id
            """, nativeQuery = true)
    List<Player> findSquad(Long runId, Long teamId);

    Page<Player> findByNameContainingIgnoreCase(String name, Pageable pageable);

    @Modifying
    @Query(value = "insert into team_players(team_id, player_id) values (?1, ?2) on conflict do nothing",
            nativeQuery = true)
    void addToTeam(Long teamId, Long playerId);

    @Modifying
    @Query(value = "delete from team_players where team_id = ?1 and player_id = ?2", nativeQuery = true)
    int removeFromTeam(Long teamId, Long playerId);

    @Query("select p from Team t join t.players p where t.id = ?1 order by p.name, p.id")
    List<Player> findByTeamId(Long teamId);
}
