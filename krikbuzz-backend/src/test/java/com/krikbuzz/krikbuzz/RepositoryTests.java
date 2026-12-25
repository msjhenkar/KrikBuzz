package com.krikbuzz.krikbuzz;

import com.krikbuzz.krikbuzz.entity.*;
import com.krikbuzz.krikbuzz.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class RepositoryTests {
    @Autowired UserRepository users;
    @Autowired TeamRepository teams;
    @Autowired PlayerRepository players;
    @Autowired MatchRepository matches;
    @Autowired MatchRunRepository runs;
    @Autowired InningsRepository innings;
    @Autowired OverRepository overs;
    @Autowired BallRepository balls;
    @Autowired ScorecardRepository scores;
    @Autowired OverScoreRepository overScores;
    @Autowired PredictionRepository predictions;
    @Autowired CommentaryRepository commentaries;
    @Autowired ChatMessageRepository chat;
    @Autowired LeaderboardRepository leaderboard;

    private User fan() {
        User user = new User();
        user.setEmail(UUID.randomUUID() + "@example.org");
        user.setDisplayName("Fan");
        user.setPasswordHash("test");
        return users.save(user);
    }

    @Test
    void emailLookupMatchesUniqueIndex() {
        User fan = fan();
        String email = " " + fan.getEmail().toUpperCase() + " ";
        assertTrue(users.existsByEmailIgnoreCase(email));
        assertEquals(fan, users.findByEmailIgnoreCase(email).orElseThrow());
    }

    @Test
    void replayAndScoresUseTheCorrectMatchAndRun() {
        Match demo = matches.findByPublicId("demo").orElseThrow();
        Match game = new Match();
        game.setPublicId(UUID.randomUUID().toString());
        game.setHomeTeam(teams.findByShortNameIgnoreCase("IND").orElseThrow());
        game.setAwayTeam(demo.getAwayTeam());
        game.setStatus("live");
        matches.save(game);
        assertEquals(game, matches.lockByPublicId(game.getPublicId()).orElseThrow());

        MatchRun run = new MatchRun();
        run.setMatch(game);
        run.setRunNumber(1);
        run.setStatus("live");
        runs.save(run);
        assertEquals(run, runs.findLiveByMatchId(game.getId()).orElseThrow());

        Innings first = new Innings();
        first.setMatch(game);
        first.setMatchRun(run);
        first.setInningsNumber(1);
        first.setBattingSide("home");
        innings.save(first);
        Over over = new Over();
        over.setInnings(first);
        over.setOverNumber(1);
        overs.save(over);
        assertEquals(over, overs.lockById(over.getId()).orElseThrow());

        User user = fan();
        Prediction pick = new Prediction();
        pick.setUser(user);
        pick.setOver(over);
        pick.setBucket("0-5");
        predictions.save(pick);
        assertTrue(predictions.existsByUserIdAndOverId(user.getId(), over.getId()));
        assertEquals(List.of(pick), predictions.findByOverIdAndPointsIsNull(over.getId(), Limit.of(10)));

        List<Player> home = players.findByTeamId(game.getHomeTeam().getId());
        Player bowler = players.findByTeamId(game.getAwayTeam().getId()).getFirst();
        for (int number = 1; number <= 3; number++) {
            Ball ball = new Ball();
            ball.setOver(over);
            ball.setSequenceNumber(number);
            ball.setStriker(home.getFirst());
            ball.setNonStriker(home.get(1));
            ball.setBowler(bowler);
            ball.setBatRuns(number);
            balls.save(ball);
        }
        var replay = balls.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(game.getId(), 1);
        assertEquals(List.of(2L, 3L), replay.stream().map(Ball::getSeq).toList());
        assertEquals(List.of(replay.getFirst()),
                balls.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(game.getId(), 1, Limit.of(1)));
        assertTrue(commentaries.findByBallId(replay.getFirst().getId()).isPresent());
        assertEquals(6, scores.findByMatchRunId(run.getId()).getFirst().getRuns());
        assertEquals(3, overScores.findById(over.getId()).orElseThrow().getLegalBalls());
    }

    @Test
    void leaderboardBreaksTiesAndChatFiltersBlockedMessages() {
        Match game = matches.findByPublicId("demo").orElseThrow();
        MatchRun run = new MatchRun();
        run.setMatch(game);
        run.setRunNumber(Long.MAX_VALUE);
        runs.save(run);
        User first = fan();
        User second = fan();
        for (User user : List.of(first, second)) {
            LeaderboardEntry entry = new LeaderboardEntry();
            entry.setId(new LeaderboardId(run.getId(), user.getId()));
            entry.setMatchRun(run);
            entry.setUser(user);
            entry.setTotalPoints(30);
            entry.setTotalPredictions(10);
            entry.setCorrectPredictions(user == first ? 0 : 3);
            leaderboard.save(entry);
        }
        var top = leaderboard.findByMatchRunIdOrderByTotalPointsDescCorrectPredictionsDescUserIdAsc(
                run.getId(), Limit.of(1));
        assertEquals(List.of(second), top.stream().map(LeaderboardEntry::getUser).toList());

        for (String status : List.of("APPROVED", "BLOCKED")) {
            ChatMessage message = new ChatMessage();
            message.setMatch(game);
            message.setUser(first);
            message.setModerationStatus(status);
            message.setMessage("Hello");
            chat.save(message);
        }
        var recent = chat.findByMatchIdAndModerationStatusOrderByCreatedAtDescIdDesc(
                game.getId(), "APPROVED", Limit.of(1));
        assertEquals(first, recent.getFirst().getUser());
        assertEquals("APPROVED", recent.getFirst().getModerationStatus());
    }
}
