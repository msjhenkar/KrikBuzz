package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Scorecard;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ScorecardRepository extends Repository<Scorecard, Long> {
    Optional<Scorecard> findById(Long inningsId);

    @Query("""
            select s from Scorecard s join Innings i on i.id = s.inningsId
            where i.matchRun.id = ?1 order by s.inningsNumber
            """)
    List<Scorecard> findByMatchRunId(Long matchRunId);
}
