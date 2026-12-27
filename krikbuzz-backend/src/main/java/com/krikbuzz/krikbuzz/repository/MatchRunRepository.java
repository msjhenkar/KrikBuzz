package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.MatchRun;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MatchRunRepository extends JpaRepository<MatchRun, Long> {
    Optional<MatchRun> findFirstByMatch_IdOrderByRunNumberDesc(Long matchId);

    Optional<MatchRun> findFirstByMatch_IdAndRunNumberLessThanOrderByRunNumberDesc(Long matchId, long before);

    @Query("select r from MatchRun r where r.match.id = ?1 and r.status = 'live'")
    Optional<MatchRun> findLiveByMatchId(Long matchId);
}
