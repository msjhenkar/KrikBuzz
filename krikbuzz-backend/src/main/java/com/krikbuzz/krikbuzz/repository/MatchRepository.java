package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Match;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MatchRepository extends JpaRepository<Match, Long> {
    Optional<Match> findByPublicId(String publicId);

    List<Match> findByStatus(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.publicId = ?1")
    Optional<Match> lockByPublicId(String publicId);

    boolean existsByHomeTeam_IdOrAwayTeam_Id(Long homeId, Long awayId);
}
