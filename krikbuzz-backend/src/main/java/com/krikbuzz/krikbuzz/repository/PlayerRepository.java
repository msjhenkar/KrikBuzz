package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Player;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    @Query("select p from Team t join t.players p where t.id = ?1 order by p.name, p.id")
    List<Player> findByTeamId(Long teamId);
}
