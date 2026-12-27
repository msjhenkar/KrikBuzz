package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scoring.*;
import com.krikbuzz.krikbuzz.entity.Match;
import com.krikbuzz.krikbuzz.entity.MatchRun;
import com.krikbuzz.krikbuzz.entity.Player;
import com.krikbuzz.krikbuzz.repository.*;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
public class DemoSimulator {
    private final MatchRepository matches;
    private final TeamRepository teams;
    private final MatchRunRepository runs;
    private final BallRepository balls;
    private final PlayerRepository players;
    private final ScoringService scoring;
    private final DemoOutcomes outcomes;
    private final JdbcTemplate db;

    // The scheduler and admin requests serialize on the same row as manual scoring.
    @Transactional
    public LiveScore advance(String publicId) {
        Match match = matches.lockByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
        if (!match.isDemo() || match.getOversPerInnings() == null) {
            throw new ResponseStatusException(CONFLICT, "Simulation requires a demo match");
        }
        var run = runs.findFirstByMatch_IdOrderByRunNumberDesc(match.getId()).orElseThrow();
        if ("completed".equals(run.getStatus())) run = restart(match, run);
        if (!"live".equals(run.getStatus()) || !"live".equals(match.getStatus())) {
            throw new ResponseStatusException(CONFLICT, "Demo is not live");
        }

        var score = scoring.score(publicId);
        var current = score.innings().isEmpty() ? null : score.innings().getLast();
        if (current == null || current.strikerId() == null) {
            current = open(match, run, current);
        }
        long bowlingTeam = otherTeam(match, current.battingTeamId());
        long bowler = current.currentBowlerId() != null ? current.currentBowlerId()
                : chooseBowler(run, current, bowlingTeam);
        var outcome = outcomes.next(current, players.getReferenceById(current.strikerId()),
                players.getReferenceById(bowler));
        Long dismissed = outcome.wicket() ? current.strikerId() : null;
        Long replacement = outcome.wicket() ? replacement(run, current) : null;
        var request = new BallRequest(score.lastSeq(), bowler, outcome.runs(), outcome.wides(),
                outcome.noBalls(), 0, 0, 0, dismissed, outcome.wicket() ? "BOWLED" : null, replacement);
        var result = scoring.deliver(publicId, current.inningsId(), request);

        // Keep the public match live even at the end of a chase. The completed run
        // retains its result and the sequence continues on the same match row.
        if ("completed".equals(result.status())) {
            open(match, restart(match, run), null);
        } else if ("completed".equals(result.innings().getLast().status())) {
            open(match, run, result.innings().getLast());
        }
        return result;
    }

    private MatchRun restart(Match match, MatchRun previous) {
        runs.flush(); // release the unique live-run slot before inserting its successor
        var next = new MatchRun();
        next.setMatch(match);
        next.setRunNumber(previous.getRunNumber() + 1);
        next.setStartedAt(Instant.now());
        next.setStatus("live");
        match.setStatus("live");
        return runs.saveAndFlush(next);
    }

    private InningsScore open(Match match, MatchRun run, InningsScore previous) {
        boolean chasing = previous != null && "completed".equals(previous.status());
        Long team = chasing ? otherTeam(match, previous.battingTeamId()) : toss(match, run);
        var roster = chasing ? players.findSquad(run.getId(), team) : players.findByTeamId(team);
        var ids = roster.stream().map(Player::getId).sorted().toList();
        if (ids.size() < 2) throw new ResponseStatusException(CONFLICT, "Missing demo openers");
        var score = scoring.start(match.getPublicId(), new StartInningsRequest(team, ids.get(0), ids.get(1)));
        var current = score.innings().getLast();
        // Keep future overs available for predictions in every innings and loop.
        db.update("""
                insert into overs(innings_id, over_number)
                select ?, generate_series(1, ?) on conflict (innings_id, over_number) do nothing
                """, current.inningsId(), match.getOversPerInnings());
        return current;
    }

    private long toss(Match match, MatchRun run) {
        // Only use disjoint playing XIs. Prefer a different fixture on each restart.
        var pair = db.queryForList("""
                with eligible as (
                    select team_id from team_players group by team_id having count(*)=11
                )
                select h.team_id as home, a.team_id as away
                from eligible h cross join eligible a
                where h.team_id<>a.team_id and not exists (
                    select 1 from team_players x join team_players y using(player_id)
                    where x.team_id=h.team_id and y.team_id=a.team_id
                )
                order by (h.team_id in (?,?) and a.team_id in (?,?)), random() limit 1
                """, match.getHomeTeam().getId(), match.getAwayTeam().getId(),
                match.getHomeTeam().getId(), match.getAwayTeam().getId());
        if (pair.isEmpty()) throw new ResponseStatusException(CONFLICT, "Two complete demo squads required");
        long home = (Long) pair.getFirst().get("home");
        long away = (Long) pair.getFirst().get("away");
        match.setHomeTeam(teams.getReferenceById(home));
        match.setAwayTeam(teams.getReferenceById(away));
        var random = java.util.concurrent.ThreadLocalRandom.current();
        long winner = random.nextBoolean() ? home : away;
        boolean bat = random.nextBoolean();
        run.setHomeTeamId(home);
        run.setAwayTeamId(away);
        run.setTossWinnerId(winner);
        run.setTossDecision(bat ? "bat" : "bowl");
        return bat ? winner : otherTeam(match, winner);
    }

    private long otherTeam(Match match, long batting) {
        return match.getHomeTeam().getId() == batting
                ? match.getAwayTeam().getId() : match.getHomeTeam().getId();
    }

    private long chooseBowler(MatchRun run, InningsScore current, long team) {
        var squad = players.findSquad(run.getId(), team);
        var specialists = squad.stream().filter(p -> "BOWLER".equals(p.getRole())
                || "ALL_ROUNDER".equals(p.getRole())).toList();
        List<Player> rotation = specialists.size() >= 2 ? specialists : squad;
        int index = (int) ((current.legalBalls() / 6) % rotation.size());
        Long previous = balls.findFirstByOver_Innings_IdOrderBySeqDesc(current.inningsId())
                .map(b -> b.getBowler().getId()).orElse(null);
        if (rotation.get(index).getId().equals(previous)) index = (index + 1) % rotation.size();
        return rotation.get(index).getId();
    }

    private Long replacement(MatchRun run, InningsScore current) {
        if (current.legalBalls() + 1 >= current.ballLimit() || current.wickets() >= 9) return null;
        return db.queryForList("""
                select player_id from match_squads s
                where match_run_id=? and team_id=? and player_id not in (?, ?)
                  and not exists (select 1 from active_balls b join overs o on o.id=b.over_id
                                  where o.innings_id=? and b.dismissed_player_id=s.player_id)
                order by player_id limit 1
                """, Long.class, run.getId(), current.battingTeamId(), current.strikerId(),
                current.nonStrikerId(), current.inningsId()).stream().findFirst().orElse(null);
    }
}
