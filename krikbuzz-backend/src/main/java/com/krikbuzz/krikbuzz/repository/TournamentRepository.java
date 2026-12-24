package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Tournament;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TournamentRepository extends JpaRepository<Tournament, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Tournament t where t.id = ?1")
    Optional<Tournament> lockById(Long id);

    Page<Tournament> findByNameContainingIgnoreCase(String name, Pageable pageable);

    Page<Tournament> findByNameContainingIgnoreCaseAndStartsOnLessThanEqualAndEndsOnGreaterThanEqual(
            String name, LocalDate latestStart, LocalDate earliestEnd, Pageable pageable);

    List<Tournament> findByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(LocalDate latestStart, LocalDate earliestEnd);
}
