package com.krikbuzz.krikbuzz;

import com.krikbuzz.krikbuzz.service.DemoOutcomes;
import com.krikbuzz.krikbuzz.service.DemoOutcomes.Outcome;
import com.krikbuzz.krikbuzz.service.DemoSimulator;
import com.krikbuzz.krikbuzz.service.PredictionService;
import com.krikbuzz.krikbuzz.service.ScoringService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "krikbuzz.simulator.enabled=false")
@Transactional
class DemoSimulatorTest {
    @Autowired JdbcTemplate db;
    @Autowired DemoSimulator simulator;
    @Autowired ScoringService scoring;
    @MockitoBean DemoOutcomes outcomes;
    private MockMvc mvc;
    private final String id = UUID.randomUUID().toString();
    private long matchId;
    private static final Outcome DOT = new Outcome(0, 0, 0, false);
    private static final Outcome WICKET = new Outcome(0, 0, 0, true);

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        matchId = db.queryForObject("""
                insert into matches(public_id, home_team_id, away_team_id, overs_per_innings, status, is_demo)
                select ?, home_team_id, away_team_id, 2, 'live', true from matches where public_id='demo'
                returning id
                """, Long.class, id);
        db.update("insert into match_runs(match_id, run_number, status) values (?,1,'live')", matchId);
    }

    @Autowired PredictionService predictions;

    private long newFan() {
        return db.queryForObject("""
                insert into users(display_name,email,password_hash) values ('Fan',?,'fixture') returning id
                """, Long.class, UUID.randomUUID() + "@example.org");
    }

    @Test
    void publicSnapshotScopesHistoryAndPreservesCursorAcrossRollover() throws Exception {
        when(outcomes.next(argThat(i -> i != null && !i.freeHit()), any(), any())).thenReturn(DOT);
        for (int i = 0; i < 24; i++) simulator.advance(id);
        assertThat(db.queryForObject("""
                select count(*) from match_runs r join innings i on i.match_run_id=r.id
                where r.match_id=? and i.innings_number=1 and
                  (case i.batting_side when 'home' then r.home_team_id else r.away_team_id end = r.toss_winner_id)
                    = (r.toss_decision='bat')
                """, Integer.class, matchId)).isEqualTo(2);
        assertThat(db.queryForObject("""
                select count(distinct least(home_team_id,away_team_id) || '-' || greatest(home_team_id,away_team_id))
                from match_runs where match_id=?
                """, Integer.class, matchId)).isEqualTo(2);
        String url = "/api/matches/" + id + "/deliveries";
        var get = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url);
        mvc.perform(get).andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeq").value(24))
                .andExpect(jsonPath("$.runNumber").value(2))
                .andExpect(jsonPath("$.balls").isEmpty());
        simulator.advance(id);
        mvc.perform(get).andExpect(jsonPath("$.balls.length()").value(1))
                .andExpect(jsonPath("$.balls[0].seq").value(25))
                .andExpect(jsonPath("$.balls[0].runNumber").value(2));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url + "?beforeRun=2"))
                .andExpect(jsonPath("$.balls.length()").value(24))
                .andExpect(jsonPath("$.balls[23].inningsNumber").value(2));
    }

    @Test
    void finalOverBelongsToPreviousRunAndStaleClientCannotPredictNextRun() {
        when(outcomes.next(argThat(i -> i != null && !i.freeHit()), any(), any())).thenReturn(DOT);
        for (int i = 1; i <= 13; i++) simulator.advance(id);
        var run = predictions.board(id).runId();
        long fan = newFan();
        predictions.submit(id, fan, new PredictionService.Pick(2, 2, "0-5", run));
        for (int i = 14; i <= 24; i++) simulator.advance(id);
        assertThat(predictions.board(id).runId()).isNotEqualTo(run);
        assertThat(predictions.board(id).leaderboard()).isEmpty();
        assertThat(predictions.history(id, run)).extracting(PredictionService.Standing::points)
                .containsExactly(10);
        assertThatThrownBy(() -> predictions.submit(id, fan, new PredictionService.Pick(1, 1, "0-5", run)))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }

    @Test
    void repeatedSettlementDoesNotDoubleCreditAndTiesAreStable() {
        when(outcomes.next(argThat(i -> i != null && !i.freeHit()), any(), any())).thenReturn(DOT);
        simulator.advance(id);
        long first = newFan(), second = newFan();
        var pick = new PredictionService.Pick(1, 2, "6-10", null);
        var receipt = predictions.submit(id, second, pick);
        predictions.submit(id, first, pick);
        for (int i = 2; i <= 12; i++) simulator.advance(id);
        long over = db.queryForObject("select over_id from predictions where id=?", Long.class, receipt.id());
        predictions.settle(over);
        var board = predictions.board(id).leaderboard();
        assertThat(board).extracting(PredictionService.Standing::userId).containsExactly(first, second);
        assertThat(board).allMatch(row -> row.points() == 3 && row.totalPredictions() == 1);
    }

    @Test
    void simulationIsAnAdminOnlySingleStep() throws Exception {
        var url = "/api/matches/" + id + "/simulate";
        mvc.perform(post(url)).andExpect(status().isUnauthorized());
        mvc.perform(post(url).with(user("fan").roles("FAN"))).andExpect(status().isForbidden());
        verifyNoInteractions(outcomes);
        when(outcomes.next(argThat(i -> i != null && !i.freeHit()), any(), any())).thenReturn(new Outcome(4, 0, 0, false));
        mvc.perform(post(url).with(user("admin").roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeq").value(1))
                .andExpect(jsonPath("$.innings[0].runs").value(4));
        assertThat(scoring.replay(id, 0)).hasSize(1);
    }

    @Test
    void refusesToSimulateOrdinaryMatches() throws Exception {
        db.update("update matches set is_demo=false where id=?", matchId);
        mvc.perform(post("/api/matches/" + id + "/simulate").with(user("admin").roles("ADMIN")))
                .andExpect(status().isConflict());
        verifyNoInteractions(outcomes);
    }

    @Test
    void resumesAcrossExtrasFreeHitsAndOverBoundaries() {
        when(outcomes.next(argThat(i -> i != null && !i.freeHit()), any(), any())).thenReturn(new Outcome(0, 0, 1, false), DOT);
        when(outcomes.next(argThat(i -> i != null && i.freeHit()), any(), any())).thenReturn(new Outcome(0, 1, 0, false), DOT);
        assertThat(simulator.advance(id).innings().getFirst().freeHit()).isTrue();
        var wide = simulator.advance(id).innings().getFirst();
        assertThat(wide.freeHit()).isTrue();
        assertThat(wide.legalBalls()).isZero();
        assertThat(wide.runs()).isEqualTo(2);
        for (int i = 0; i < 7; i++) simulator.advance(id);
        var history = scoring.replay(id, 0);
        assertThat(history).hasSize(9);
        assertThat(history.subList(0, 8)).allMatch(b -> b.bowlerId().equals(history.getFirst().bowlerId()));
        assertThat(history.getLast().bowlerId()).isNotEqualTo(history.getFirst().bowlerId());
        assertThat(history.getLast().legalBallsAfter()).isEqualTo(7);
        assertThat(history.getLast().overNumber()).isEqualTo(2);
    }

    @Test
    void allOutAndSuccessfulChaseStartAnotherLiveRunWithoutResettingReplay() {
        when(outcomes.next(argThat(i -> i != null && !i.freeHit()), any(), any())).thenReturn(WICKET);
        for (int i = 0; i < 10; i++) simulator.advance(id);
        assertThat(scoring.replay(id, 0)).extracting(b -> b.dismissedPlayerId())
                .doesNotContainNull().doesNotHaveDuplicates();
        when(outcomes.next(argThat(i -> i != null && !i.freeHit()), any(), any())).thenReturn(new Outcome(1, 0, 0, false));
        var result = simulator.advance(id);
        assertThat(result.status()).isEqualTo("completed");
        assertThat(result.innings().getLast().target()).isEqualTo(1);
        assertThat(result.winnerTeamId()).isEqualTo(result.innings().getLast().battingTeamId());
        assertThat(scoring.score(id).status()).isEqualTo("live");
        var next = simulator.advance(id);
        assertThat(next.lastSeq()).isEqualTo(12);
        assertThat(next.innings()).hasSize(1);
        assertThat(next.innings().getFirst().runs()).isEqualTo(1);
        assertThat(scoring.replay(id, 9)).extracting(b -> b.seq()).containsExactly(10L, 11L, 12L);
        assertThat(db.queryForList("select status from match_runs where match_id=? order by run_number",
                String.class, matchId)).containsExactly("completed", "live");
        assertThat(db.queryForObject("""
                select count(*) from commentaries c join balls b on b.id=c.ball_id where b.match_id=?
                """, Integer.class, matchId)).isEqualTo(12);
    }

    @Test
    void repeatedTiesRollOverOnTheFinalLegalBall() {
        when(outcomes.next(argThat(i -> i != null && !i.freeHit()), any(), any())).thenReturn(DOT);
        for (int n = 1; n <= 48; n++) {
            var result = simulator.advance(id);
            assertThat(result.lastSeq()).isEqualTo(n);
            if (n % 24 == 0) {
                assertThat(result.status()).isEqualTo("completed");
                assertThat(result.winnerTeamId()).isNull();
            }
        }
        assertThat(scoring.score(id).innings().getFirst().legalBalls()).isZero();
        assertThat(db.queryForObject("select count(*) from match_runs where match_id=?",
                Integer.class, matchId)).isEqualTo(3);
    }
}
