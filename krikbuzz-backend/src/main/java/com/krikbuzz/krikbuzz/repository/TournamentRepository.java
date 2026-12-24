package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Tournament;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TournamentRepository extends JpaRepository<Tournament, Long> {
    List<Tournament> findByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(LocalDate latestStart, LocalDate earliestEnd);
}
