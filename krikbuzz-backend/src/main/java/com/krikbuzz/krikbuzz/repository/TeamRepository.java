package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Team;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, Long> {
    Optional<Team> findByShortNameIgnoreCase(String shortName);

    boolean existsByShortNameIgnoreCase(String shortName);

    boolean existsByShortNameIgnoreCaseAndIdNot(String shortName, Long id);

    Page<Team> findByNameContainingIgnoreCaseOrShortNameContainingIgnoreCase(
            String name, String shortName, Pageable pageable);

    boolean existsByIdAndPlayersIsNotEmpty(Long id);
}
