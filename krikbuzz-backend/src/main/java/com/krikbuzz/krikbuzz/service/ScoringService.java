package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scoring.*;
import com.krikbuzz.krikbuzz.entity.*;
import com.krikbuzz.krikbuzz.repository.*;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ScoringService {
    private final com.krikbuzz.krikbuzz.realtime.ScoreEventPublisher events;
    private final MatchRepository matches;
    private final MatchRunRepository runs;
    private final InningsRepository innings;
    private final OverRepository overs;
    private final BallRepository balls;
    private final MatchSquadRepository squads;
    private final PlayerRepository players;
    private final EntityManager em;

    public LiveScore score(String publicId) {
        Match match = find(publicId);
        return snapshot(match, runs.findFirstByMatch_IdOrderByRunNumberDesc(match.getId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match run not found")));
    }

    public List<DeliveryResponse> history(String publicId, long after, int limit) {
        if (after < 0 || limit < 1 || limit > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid cursor or limit (1-100)");
        }
        return balls.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(find(publicId).getId(), after, Limit.of(limit))
                .stream().map(DeliveryResponse::from).toList();
    }

    private Match find(String publicId) {
        return matches.findByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
    }

    private MatchRun lockLive(String publicId) {
        Match match = matches.lockByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
        if (!"live".equals(match.getStatus()) || match.getOversPerInnings() == null) {
            throw new ResponseStatusException(CONFLICT, "A live limited-overs match is required");
        }
        return runs.findLiveByMatchId(match.getId())
                .orElseThrow(() -> new ResponseStatusException(CONFLICT, "No live match run"));
    }

    @Transactional
    public LiveScore start(String publicId, StartInningsRequest request) {
        return begin(lockLive(publicId), request, false);
    }

    @Transactional
    public LiveScore superOver(String publicId, long expectedSeq, StartInningsRequest request) {
        MatchRun run = editable(publicId, expectedSeq, true);
        advanceCursor(run.getMatch());
        return begin(run, request, true);
    }

    private LiveScore begin(MatchRun run, StartInningsRequest request, boolean tieBreak) {
        Match match = run.getMatch();
        String publicId = match.getPublicId();
        var existing = innings.findByMatchRunIdOrderByInningsNumber(run.getId());
        String side = sideFor(match, request.battingTeamId());
        Innings current;
        Integer target = null;
        if (tieBreak) {
            if (existing.size() < 2 || existing.size() % 2 != 0 || last(existing.getLast()) == null
                    || !"completed".equals(existing.getLast().getStatus())) {
                throw new ResponseStatusException(CONFLICT, "Complete both innings first");
            }
            if (!side.equals(existing.getLast().getBattingSide())) {
                throw new ResponseStatusException(BAD_REQUEST, "The chasing side bats first in the super over");
            }
            current = new Innings();
        } else if (existing.isEmpty()) {
            current = new Innings();
        } else {
            Innings first = existing.getLast();
            if (existing.size() % 2 == 0) {
                throw new ResponseStatusException(CONFLICT, "Second innings already started");
            }
            if ("completed".equals(first.getStatus())) {
                if (side.equals(first.getBattingSide())) {
                    throw new ResponseStatusException(BAD_REQUEST, "The other team must chase");
                }
                Ball finalBall = last(first);
                target = finalBall == null ? 1 : Math.toIntExact(finalBall.getScoreAfter() + 1);
                current = new Innings();
            } else {
                // The demo migration pre-creates an empty first innings and its overs.
                if (first.getStriker() != null || last(first) != null || !side.equals(first.getBattingSide())) {
                    throw new ResponseStatusException(CONFLICT, "Innings already in progress");
                }
                current = first;
            }
        }
        if (target == null && !tieBreak) {
            try {
                squads.snapshot(run.getId(), match.getHomeTeam().getId(), match.getAwayTeam().getId());
            } catch (DuplicateKeyException ex) {
                throw new ResponseStatusException(CONFLICT, "A player belongs to both teams", ex);
            }
            if (squads.players(run.getId(), match.getHomeTeam().getId()).size() < 2
                    || squads.players(run.getId(), match.getAwayTeam().getId()).size() < 2) {
                throw new ResponseStatusException(CONFLICT, "Each team needs at least two players");
            }
        }
        var batting = squads.players(run.getId(), request.battingTeamId());
        if (request.strikerId().equals(request.nonStrikerId()) || !batting.contains(request.strikerId())
                || !batting.contains(request.nonStrikerId())) {
            throw new ResponseStatusException(BAD_REQUEST, "Choose two distinct batters from the batting team");
        }
        current.setMatch(match);
        current.setMatchRun(run);
        int number = current.getId() == null ? existing.size() + 1 : 1;
        current.setInningsNumber(number);
        current.setBallLimit(number > 2 ? 6 : 6 * match.getOversPerInnings());
        current.setBattingSide(side);
        current.setTarget(target);
        current.setStriker(players.getReferenceById(request.strikerId()));
        current.setNonStriker(players.getReferenceById(request.nonStrikerId()));
        current.setStatus("live");
        current.setStartedAt(Instant.now());
        innings.saveAndFlush(current);
        overFor(current, 1);
        events.scoreChanged(publicId);
        return snapshot(match, run);
    }

    private static String sideFor(Match match, Long team) {
        if (team.equals(match.getHomeTeam().getId())) return "home";
        if (team.equals(match.getAwayTeam().getId())) return "away";
        throw new ResponseStatusException(BAD_REQUEST, "Unknown batting team for this match");
    }

    private Over overFor(Innings current, int number) {
        return overs.findByInningsIdAndOverNumber(current.getId(), number).orElseGet(() -> {
            Over over = new Over();
            over.setInnings(current);
            over.setOverNumber(number);
            return overs.saveAndFlush(over);
        });
    }

    @Transactional
    public LiveScore deliver(String publicId, Long inningsId, BallRequest request) {
        MatchRun run = lockLive(publicId);
        Match match = run.getMatch();
        if (match.getLastSeq() != request.expectedSeq()) {
            throw new ResponseStatusException(CONFLICT, "Score changed. Refresh before submitting a delivery");
        }
        Innings current = innings.findById(inningsId)
                .filter(i -> i.getMatchRun().getId().equals(run.getId()))
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Innings not found"));
        if (!"live".equals(current.getStatus()) || current.getStriker() == null) {
            throw new ResponseStatusException(CONFLICT, "Start an innings before scoring");
        }
        Ball previous = last(current);
        long legal = previous == null ? 0 : previous.getLegalBallsAfter();
        int number = Math.toIntExact(legal / 6 + 1);
        Over over = overFor(current, number);
        boolean sameOver = previous != null && previous.getOver().getId().equals(over.getId());
        boolean home = "home".equals(current.getBattingSide());
        Team batting = home ? match.getHomeTeam() : match.getAwayTeam();
        Team bowling = home ? match.getAwayTeam() : match.getHomeTeam();
        if (!squads.players(run.getId(), bowling.getId()).contains(request.bowlerId())) {
            throw new ResponseStatusException(BAD_REQUEST, "Select a bowler from the fielding team");
        }
        if (previous != null && sameOver != request.bowlerId().equals(previous.getBowler().getId())) {
            throw new ResponseStatusException(BAD_REQUEST, "Keep one bowler per over and change at the boundary");
        }
        Ball ball = new Ball();
        ball.setOver(over);
        ball.setFreeHitBefore(current.isFreeHit());
        ball.setSequenceNumber(sameOver ? previous.getSequenceNumber() + 1 : 1);
        ball.setStriker(current.getStriker());
        ball.setNonStriker(current.getNonStriker());
        ball.setBowler(players.getReferenceById(request.bowlerId()));
        ball.setBatRuns(request.batRuns());
        ball.setWides(request.wides());
        ball.setNoBalls(request.noBalls());
        ball.setByes(request.byes());
        ball.setLegByes(request.legByes());
        ball.setPenaltyRuns(request.penaltyRuns());
        ball.setDismissedPlayer(DeliveryRules.dismissed(current, request));
        ball.setWicketType(request.wicketType());

        // The database assigns seq, cumulative totals, legality and over completion.
        ball = balls.save(ball);
        em.flush();
        em.refresh(match);
        var squad = squads.players(run.getId(), batting.getId());
        boolean chased = current.getTarget() != null && ball.getScoreAfter() >= current.getTarget();
        if (chased && request.dismissedPlayerId() != null) {
            throw new ResponseStatusException(BAD_REQUEST, "A wicket cannot follow the winning run");
        }
        boolean finished = chased || ball.getLegalBallsAfter() >=
                (current.getBallLimit() == null ? 6L * match.getOversPerInnings() : current.getBallLimit())
                || ball.getWicketsAfter() >= Math.min(current.getInningsNumber() > 2 ? 2 : 10, squad.size() - 1);
        boolean overFinished = ball.isLegal() && ball.getLegalBallsAfter() % 6 == 0;
        if (finished) {
            if (request.nextBatterId() != null) {
                throw new ResponseStatusException(BAD_REQUEST, "No replacement needed at innings end");
            }
            finish(current, ball, batting, bowling, chased);
        } else {
            Player replacement = replacement(current, request, squad);
            DeliveryRules.advance(current, request, replacement, overFinished);
            if (overFinished) overFor(current, number + 1);
        }
        events.scoreChanged(publicId);
        return snapshot(match, run);
    }

    private Player replacement(Innings current, BallRequest request, List<Long> squad) {
        if (request.dismissedPlayerId() == null) return null;
        Long id = request.nextBatterId();
        if (id == null || !squad.contains(id) || id.equals(current.getStriker().getId())
                || id.equals(current.getNonStriker().getId())
                || balls.existsByOver_Innings_IdAndDismissedPlayer_Id(current.getId(), id)) {
            throw new ResponseStatusException(BAD_REQUEST, "Choose an eligible replacement batter");
        }
        return players.getReferenceById(id);
    }

    private void finish(Innings current, Ball ball, Team batting, Team bowling, boolean chased) {
        Instant now = Instant.now();
        current.setStatus("completed");
        current.setEndedAt(now);
        current.setFreeHit(false);
        if (current.getTarget() == null) return;
        MatchRun run = current.getMatchRun();
        run.setStatus("completed");
        run.setEndedAt(now);
        current.getMatch().setStatus("completed");
        if (chased) run.setWinnerTeam(batting);
        else if (ball.getScoreAfter() < current.getTarget() - 1L) run.setWinnerTeam(bowling);
    }

    private final TeamRepository teams;
    private final org.springframework.jdbc.core.JdbcTemplate db;

    private MatchRun editable(String publicId, long expectedSeq, boolean tieBreak) {
        Match match = matches.lockByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
        if (match.getLastSeq() != expectedSeq || !List.of("live", "completed").contains(match.getStatus())) {
            throw new ResponseStatusException(CONFLICT, "Refresh the match before editing");
        }
        MatchRun run = runs.findFirstByMatch_IdOrderByRunNumberDesc(match.getId()).orElseThrow();
        if (tieBreak && (!"completed".equals(match.getStatus()) || run.getWinnerTeam() != null)) {
            throw new ResponseStatusException(CONFLICT, "Super overs require a completed tie");
        }
        if ("completed".equals(match.getStatus())) {
            var ids = List.of(match.getHomeTeam().getId(), match.getAwayTeam().getId());
            teams.lockForScheduling(ids);
            if (matches.hasLiveMatch(ids)) throw new ResponseStatusException(CONFLICT, "Team already live");
            match.setStatus("live");
            run.setStatus("live");
            run.setEndedAt(null);
            run.setWinnerTeam(null);
        }
        return run;
    }

    private void advanceCursor(Match match) {
        em.flush();
        db.update("update matches set last_seq=last_seq+1 where id=?", match.getId());
        em.refresh(match);
    }

    @Transactional
    public LiveScore undo(String publicId, Long inningsId, long expectedSeq) {
        MatchRun run = editable(publicId, expectedSeq, false);
        var list = innings.findByMatchRunIdOrderByInningsNumber(run.getId());
        if (list.isEmpty() || !list.getLast().getId().equals(inningsId)) {
            throw new ResponseStatusException(CONFLICT, "Only the latest innings can be edited");
        }
        Innings current = list.getLast();
        Ball ball = last(current);
        if (ball == null) throw new ResponseStatusException(CONFLICT, "No delivery to undo");
        db.update("insert into withdrawn_balls(ball_id) values (?)", ball.getId());
        boolean empty = balls.findByOverIdOrderBySequenceNumber(ball.getOver().getId()).isEmpty();
        db.update("""
                update overs set status=case when ? then 'UPCOMING' else 'IN_PROGRESS' end,
                completed_at=null, result_bucket=null,
                bowler_id=case when ? then null else bowler_id end,
                started_at=case when ? then null else started_at end where id=?
                """, empty, empty, empty, ball.getOver().getId());
        current.setStatus("live");
        current.setEndedAt(null);
        current.setStriker(ball.getStriker());
        current.setNonStriker(ball.getNonStriker());
        current.setFreeHit(ball.isFreeHitBefore());
        advanceCursor(run.getMatch());
        events.scoreChanged(publicId);
        return snapshot(run.getMatch(), run);
    }

    @Transactional
    public LiveScore revise(String publicId, ChaseRevision request) {
        MatchRun run = lockLive(publicId);
        Match match = run.getMatch();
        var list = innings.findByMatchRunIdOrderByInningsNumber(run.getId());
        if (match.getLastSeq() != request.expectedSeq() || list.size() != 2
                || !"live".equals(list.getLast().getStatus())) {
            throw new ResponseStatusException(CONFLICT, "Refresh the live regulation chase");
        }
        Innings chase = list.getLast();
        Ball latest = last(chase);
        long used = latest == null ? 0 : latest.getLegalBallsAfter();
        if (request.ballLimit() < used || request.ballLimit() > 6L * match.getOversPerInnings()) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid chase allocation");
        }
        chase.setTarget(request.targetFor(last(list.getFirst()).getScoreAfter()));
        chase.setBallLimit(request.ballLimit());
        chase.setRevised(true);
        if (latest != null && (used == request.ballLimit() || latest.getScoreAfter() >= chase.getTarget())) {
            boolean home = "home".equals(chase.getBattingSide());
            finish(chase, latest, home ? match.getHomeTeam() : match.getAwayTeam(),
                    home ? match.getAwayTeam() : match.getHomeTeam(), latest.getScoreAfter() >= chase.getTarget());
        }
        advanceCursor(match);
        events.scoreChanged(publicId);
        return snapshot(match, run);
    }

    private Ball last(Innings current) {
        return balls.findFirstByOver_Innings_IdOrderBySeqDesc(current.getId()).orElse(null);
    }

    private LiveScore snapshot(Match match, MatchRun run) {
        var scores = innings.findByMatchRunIdOrderByInningsNumber(run.getId()).stream()
                .map(this::summary).toList();
        return new LiveScore(match.getPublicId(), match.getStatus(), match.getLastSeq(),
                run.getWinnerTeam() == null ? null : run.getWinnerTeam().getId(), scores);
    }

    private InningsScore summary(Innings current) {
        Ball ball = last(current);
        long legal = ball == null ? 0 : ball.getLegalBallsAfter();
        Match match = current.getMatch();
        Team batting = "home".equals(current.getBattingSide()) ? match.getHomeTeam() : match.getAwayTeam();
        boolean active = "live".equals(current.getStatus()) && current.getStriker() != null;
        boolean midOver = ball != null && (!ball.isLegal() || legal % 6 != 0);
        return new InningsScore(current.getId(), current.getInningsNumber(), batting.getId(),
                current.getStatus(), current.getTarget(), ball == null ? 0 : ball.getScoreAfter(),
                ball == null ? 0 : ball.getWicketsAfter(), legal, legal / 6 + "." + legal % 6,
                active ? current.getStriker().getId() : null, active ? current.getNonStriker().getId() : null,
                active && midOver ? ball.getBowler().getId() : null, active && current.isFreeHit(), current.getBallLimit(), current.isRevised());
    }
}
