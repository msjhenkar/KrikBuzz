package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Team;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, Long> {
    Optional<Team> findByShortNameIgnoreCase(String shortName);
}
