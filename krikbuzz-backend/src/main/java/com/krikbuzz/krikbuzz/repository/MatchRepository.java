package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Match;
import com.krikbuzz.krikbuzz.dto.match.MatchResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MatchRepository extends JpaRepository<Match, Long> {
    @Query("""
            select new com.krikbuzz.krikbuzz.dto.match.MatchResponse(
                m.publicId, m.homeTeam.id, m.awayTeam.id, m.startsAt,
                m.format, m.oversPerInnings, m.status, r.winnerTeam.id,
                m.homeTeam.name, m.homeTeam.shortName, m.awayTeam.name, m.awayTeam.shortName,
                r.tossWinnerId, r.tossDecision)
            from Match m left join MatchRun r on r.match = m
            where (:status is null or m.status = :status)
              and (r.id is null or r.runNumber =
                   (select max(other.runNumber) from MatchRun other where other.match = m))
            order by m.startsAt, m.id
            """)
    Page<MatchResponse> listMatches(String status, Pageable pageable);

    Optional<Match> findByPublicId(String publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.publicId = ?1")
    Optional<Match> lockByPublicId(String publicId);
}
