package com.krikbuzz.krikbuzz;

import com.krikbuzz.krikbuzz.entity.*;
import com.krikbuzz.krikbuzz.enums.Role;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class LiveDatabaseTests {
    @Autowired EntityManager em;

    @Test
    void userDefaultsToFanAndPersistsAdminRole() {
        User user = new User();
        user.setDisplayName("Role test");
        user.setEmail(UUID.randomUUID() + "@example.org");
        user.setPasswordHash("test");
        em.persist(user);
        em.flush();
        em.refresh(user);
        assertEquals(Role.FAN, user.getRole());

        user.setRole(Role.ADMIN);
        em.flush();
        em.refresh(user);
        assertEquals(Role.ADMIN, user.getRole());
    }

    @Test
    void wideLocksPredictionsAndQueuesCommentaryWithoutAdvancingLegalBalls() {
        Match demo = em.createQuery("from Match m where m.publicId = 'demo'", Match.class).getSingleResult();
        Match game = new Match();
        game.setPublicId(UUID.randomUUID().toString());
        game.setHomeTeam(demo.getHomeTeam());
        game.setAwayTeam(demo.getAwayTeam());
        game.setStatus("live");
        em.persist(game);
        MatchRun run = new MatchRun();
        run.setMatch(game);
        run.setRunNumber(1);
        run.setStatus("live");
        em.persist(run);
        Innings innings = new Innings();
        innings.setMatch(game);
        innings.setMatchRun(run);
        innings.setInningsNumber(1);
        innings.setBattingSide("home");
        em.persist(innings);
        Over first = new Over();
        first.setInnings(innings);
        first.setOverNumber(1);
        em.persist(first);
        List<Player> home = game.getHomeTeam().getPlayers().stream().toList();
        User fan = new User();
        fan.setDisplayName("Fan");
        fan.setEmail(UUID.randomUUID() + "@example.org");
        fan.setPasswordHash("test");
        em.persist(fan);
        Prediction prediction = new Prediction();
        prediction.setUser(fan);
        prediction.setOver(first);
        prediction.setBucket("0-5");
        em.persist(prediction);

        Ball ball = new Ball();
        ball.setOver(first);
        ball.setSequenceNumber(1);
        ball.setStriker(home.get(0));
        ball.setNonStriker(home.get(1));
        ball.setBowler(game.getAwayTeam().getPlayers().iterator().next());
        ball.setWides(1);
        em.persist(ball);
        em.flush();
        assertEquals(1L, ball.getSeq());
        assertEquals(1, ball.getScoreAfter());
        assertFalse(ball.isLegal());
        assertEquals(0, ball.getLegalBallsAfter());
        em.refresh(first);
        assertEquals("IN_PROGRESS", first.getStatus());
        assertEquals("PENDING", em.createQuery("from Commentary c where c.ball = :ball", Commentary.class)
                .setParameter("ball", ball).getSingleResult().getStatus());
        assertThrows(jakarta.persistence.PersistenceException.class, () ->
                em.createNativeQuery("update predictions set bucket = '11+' where id = ?1")
                        .setParameter(1, prediction.getId()).executeUpdate());
    }
}
