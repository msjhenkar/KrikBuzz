package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.LeaderboardEntry;
import com.krikbuzz.krikbuzz.entity.LeaderboardId;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaderboardRepository extends JpaRepository<LeaderboardEntry, LeaderboardId> {
    @EntityGraph(attributePaths = "user")
    List<LeaderboardEntry> findByMatchRunIdOrderByTotalPointsDescCorrectPredictionsDescUserIdAsc(
            Long matchRunId, Limit limit);
}
