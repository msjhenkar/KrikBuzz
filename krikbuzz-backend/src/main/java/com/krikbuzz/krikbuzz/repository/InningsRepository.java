package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Innings;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InningsRepository extends JpaRepository<Innings, Long> {
    boolean existsByMatchRunIdAndStrikerIsNotNull(Long runId);

    Optional<Innings> findByMatchRunIdAndInningsNumber(Long matchRunId, int inningsNumber);

    List<Innings> findByMatchRunIdOrderByInningsNumber(Long matchRunId);
}
