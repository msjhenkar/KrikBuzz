package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Ball;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

public interface BallRepository extends Repository<Ball, Long> {
    Ball save(Ball ball);

    @EntityGraph(attributePaths = {"over.innings.matchRun"})
    List<Ball> findByOver_Innings_MatchRun_IdOrderBySeqAsc(Long runId);

    @EntityGraph(attributePaths = {"over", "striker", "nonStriker", "bowler", "dismissedPlayer"})
    List<Ball> findByOver_Innings_IdOrderBySeqAsc(Long inningsId);

    Optional<Ball> findFirstByOver_Innings_IdOrderBySeqDesc(Long inningsId);

    boolean existsByOver_Innings_IdAndDismissedPlayer_Id(Long inningsId, Long playerId);

    Optional<Ball> findById(Long id);

    @EntityGraph(attributePaths = {"over"})
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(Long matchId, long seq);

    @EntityGraph(attributePaths = {"over"})
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(Long matchId, long seq, Limit limit);
}
