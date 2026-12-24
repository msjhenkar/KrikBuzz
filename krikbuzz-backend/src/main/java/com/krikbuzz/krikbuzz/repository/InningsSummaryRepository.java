package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.InningsSummary;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InningsSummaryRepository extends JpaRepository<InningsSummary, Long> {
    Optional<InningsSummary> findByInningsId(Long inningsId);
}
