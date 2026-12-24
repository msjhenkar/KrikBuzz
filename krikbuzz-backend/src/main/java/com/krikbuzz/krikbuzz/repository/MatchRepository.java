package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Match;
import com.krikbuzz.krikbuzz.dto.match.MatchResponse;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MatchRepository extends JpaRepository<Match, Long> {
    @Query("""
            select new com.krikbuzz.krikbuzz.dto.match.MatchResponse(
                m.publicId, m.tournament.id, m.homeTeam.id, m.awayTeam.id, m.startsAt,
                m.venue, m.format, m.oversPerInnings, m.status, r.winnerTeam.id)
            from Match m left join MatchRun r on r.match = m
            where (:tournamentId is null or m.tournament.id = :tournamentId)
              and (:status is null or m.status = :status)
              and (r.id is null or r.runNumber =
                   (select max(other.runNumber) from MatchRun other where other.match = m))
            order by m.startsAt, m.id
            """)
    Page<MatchResponse> listMatches(Long tournamentId, String status, Pageable pageable);

    @Query("""
            select count(m) > 0 from Match m
            where m.publicId <> :publicId and m.status in ('scheduled', 'live')
              and m.startsAt = :startsAt and (m.homeTeam.id in :ids or m.awayTeam.id in :ids)
            """)
    boolean hasScheduleConflict(String publicId, Instant startsAt, List<Long> ids);

    @Query("""
            select count(m) > 0 from Match m where m.status = 'live'
              and (m.homeTeam.id in :ids or m.awayTeam.id in :ids)
            """)
    boolean hasLiveMatch(List<Long> ids);

    @Query("""
            select count(m) > 0 from Match m where m.tournament.id = :id
              and (m.startsAt < :start or m.startsAt >= :endExclusive)
            """)
    boolean hasMatchesOutside(Long id, Instant start, Instant endExclusive);

    Optional<Match> findByPublicId(String publicId);

    List<Match> findByStatus(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.publicId = ?1")
    Optional<Match> lockByPublicId(String publicId);

    boolean existsByHomeTeam_IdOrAwayTeam_Id(Long homeId, Long awayId);
}
