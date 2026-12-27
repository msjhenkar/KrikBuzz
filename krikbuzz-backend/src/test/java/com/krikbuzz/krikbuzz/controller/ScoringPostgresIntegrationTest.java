package com.krikbuzz.krikbuzz.controller;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "krikbuzz.simulator.enabled=true",
        "krikbuzz.moderation.url=", "krikbuzz.moderation.model=", "krikbuzz.moderation.api-key=",
        "spring.flyway.user=${SPRING_DATASOURCE_USERNAME}",
        "spring.flyway.password=${SPRING_DATASOURCE_PASSWORD}",
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres",
        "spring.flyway.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres"
})
@EnabledIfEnvironmentVariable(named = "KRIKBUZZ_AUTH_TEST_PORT", matches = "[0-9]+")
@org.springframework.test.annotation.DirtiesContext
class ScoringPostgresIntegrationTest {

    @org.springframework.boot.test.web.server.LocalServerPort
    int port;

    private static class Listener implements java.net.http.WebSocket.Listener {
        final java.util.concurrent.BlockingQueue<String> messages =
                new java.util.concurrent.LinkedBlockingQueue<>();
        final StringBuilder buffer = new StringBuilder();

        @Override
        public java.util.concurrent.CompletionStage<?> onText(java.net.http.WebSocket ws,
                CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                messages.add(buffer.toString());
                buffer.setLength(0);
            }
            ws.request(1);
            return null;
        }
    }

    @Autowired
    com.krikbuzz.krikbuzz.service.DemoSimulator demo;

    @Test
    void matchQuestionsAndCommentaryUseRecordedDeliveries() throws Exception {
        demo.advance("demo");
        for (int attempt = 0; attempt < 30; attempt++) {
            if (db.queryForObject("""
                    select count(*) from commentaries c join balls b on b.id=c.ball_id
                    join matches m on m.id=b.match_id where m.public_id='demo' and c.status='COMPLETED'
                    """, Integer.class) > 0) break;
            Thread.sleep(200);
        }
        mvc.perform(get("/api/matches/demo/commentary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].commentary").isNotEmpty());
        mvc.perform(post("/api/matches/demo/ask").contentType(APPLICATION_JSON)
                .content("{\"question\":\"Who is the top scorer?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value(
                        org.hamcrest.Matchers.startsWith("Top scorer")));
        mvc.perform(post("/api/matches/demo/ask").contentType(APPLICATION_JSON)
                .content("{\"question\":\"Who will win tomorrow?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value(
                        "I can't answer that from the recorded match data."));
    }

    @Test
    void demoStreamsScheduledBallsWithoutAnAdminOrPollingClient() throws Exception {
        long since = db.queryForObject("select last_seq from matches where public_id='demo'", Long.class);
        var listener = new Listener();
        try (var client = java.net.http.HttpClient.newHttpClient()) {
            var socket = client.newWebSocketBuilder().buildAsync(java.net.URI.create(
                    "ws://127.0.0.1:" + port + "/ws?matchId=demo&since=" + since), listener)
                    .get(5, TimeUnit.SECONDS);
            try {
                for (long expected = since + 1; expected <= since + 3; expected++) {
                    String message = listener.messages.poll(8, TimeUnit.SECONDS);
                    assertThat(message).as("scheduled demo ball %s", expected).isNotNull();
                    var ball = json.readTree(message);
                    assertThat(ball.get("seq").asLong()).isEqualTo(expected);
                    assertThat(ball.get("type").asString()).isEqualTo("ball");
                }
                mvc.perform(get("/api/matches/demo/balls?since=" + since))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.balls[2].seq").value(since + 3));
            } finally {
                socket.abort();
            }
        }
    }

    @Test
    void bareSocketStillSupportsAuthenticatedStomp() throws Exception {
        String signup = mvc.perform(post("/api/auth/signup").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name", "Asha", "email", id + "@example.org",
                        "password", UUID.randomUUID().toString()))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var listener = new Listener();
        try (var client = java.net.http.HttpClient.newHttpClient()) {
            var socket = client.newWebSocketBuilder().subprotocols("v12.stomp")
                    .buildAsync(java.net.URI.create("ws://127.0.0.1:" + port + "/ws"), listener)
                    .get(5, TimeUnit.SECONDS);
            try {
                socket.sendText("CONNECT\naccept-version:1.2\nhost:localhost\nAuthorization:Bearer "
                        + json.readTree(signup).get("token").asString() + "\n\n\0", true).join();
                assertThat(listener.messages.poll(5, TimeUnit.SECONDS)).startsWith("CONNECTED");
            } finally {
                socket.abort();
            }
        }
    }

    @Test
    void publicReplayAndNativeFanOut() throws Exception {
        fixture(20);
        open(home, a, b);
        for (int i = 0; i < 52; i++) {
            ball(i, (i / 6) % 2 == 0 ? x : y, "batRuns", 1).andExpect(status().isCreated());
        }
        mvc.perform(get(read + "/balls?since=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(51))
                .andExpect(jsonPath("$.balls[0].seq").value(2))
                .andExpect(jsonPath("$.balls[50].seq").value(52));
        mvc.perform(get(read + "/balls?since=52")).andExpect(jsonPath("$.balls").isEmpty());
        mvc.perform(get(read + "/balls?since=-1")).andExpect(status().isBadRequest());

        var sockets = new java.util.ArrayList<java.net.http.WebSocket>();
        var fans = new java.util.ArrayList<Listener>();
        try (var client = java.net.http.HttpClient.newHttpClient()) {
            try {
                String url = "ws://127.0.0.1:" + port + "/ws?matchId=" + id + "&since=";
                for (int i = 0; i < 50; i++) {
                    var listener = new Listener();
                    fans.add(listener);
                    sockets.add(client.newWebSocketBuilder().buildAsync(
                            java.net.URI.create(url + 51), listener).get(5, TimeUnit.SECONDS));
                }
                for (var fan : fans) {
                    var replay = json.readTree(fan.messages.poll(5, TimeUnit.SECONDS));
                    assertThat(replay.get("type").asString()).isEqualTo("ball");
                    assertThat(replay.get("seq").asInt()).isEqualTo(52);
                }
                long start = System.nanoTime();
                ball(52, x).andExpect(status().isCreated());
                for (var fan : fans) {
                    var live = json.readTree(fan.messages.poll(1, TimeUnit.SECONDS));
                    assertThat(live.get("seq").asInt()).isEqualTo(53);
                }
                assertThat(System.nanoTime() - start).isLessThan(TimeUnit.SECONDS.toNanos(1));
                sockets.getFirst().abort();
                ball(53, x).andExpect(status().isCreated());
                ball(54, y).andExpect(status().isCreated());
                var returning = new Listener();
                sockets.add(client.newWebSocketBuilder().buildAsync(
                        java.net.URI.create(url + 53), returning).get(5, TimeUnit.SECONDS));
                ball(55, y).andExpect(status().isCreated());
                for (int seq = 54; seq <= 56; seq++) {
                    assertThat(json.readTree(returning.messages.poll(3, TimeUnit.SECONDS))
                            .get("seq").asInt()).isEqualTo(seq);
                }
            } finally {
                sockets.forEach(java.net.http.WebSocket::abort);
            }
        }
    }

    @Autowired JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Autowired JsonMapper json;

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("brokerChannel")
    org.springframework.messaging.support.AbstractMessageChannel broker;

    @Test
    void onlyCommittedChangesReachTheMatchTopic() throws Exception {
        fixture(1);
        var messages = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var listener = new org.springframework.messaging.support.ChannelInterceptor() {
            @Override
            public org.springframework.messaging.Message<?> preSend(org.springframework.messaging.Message<?> message,
                    org.springframework.messaging.MessageChannel channel) {
                if (("/topic/matches/" + id + "/score").equals(message.getHeaders().get("simpDestination"))) {
                    messages.add(new String((byte[]) message.getPayload(), java.nio.charset.StandardCharsets.UTF_8));
                }
                return message;
            }
        };
        broker.addInterceptor(listener);
        try {
            open(home, a, b);
            ball(0, x, "batRuns", 4).andExpect(status().isCreated());
            ball(0, x).andExpect(status().isConflict());
            score();
            assertThat(messages).hasSize(2).allMatch(m -> m.contains("SCORE_CHANGED") && m.contains(id));
        } finally {
            broker.removeInterceptor(listener);
        }
    }

    private final String id = UUID.randomUUID().toString();
    private final String admin = "/api/admin/matches/" + id;
    private final String read = "/api/matches/" + id;
    private long home, away, a, b, c, d, x, y, innings;

    private long team(String code) {
        return db.queryForObject("insert into teams(name,short_name) values (?,?) returning id",
                Long.class, code, code + id.substring(0, 7));
    }

    private long player(long team, String name) {
        long player = db.queryForObject("insert into players(name) values (?) returning id", Long.class, name);
        db.update("insert into team_players(team_id, player_id) values (?,?)", team, player);
        return player;
    }

    private void fixture(int overs) {
        home = team("SC");
        away = team("VS");
        a = player(home, "Alpha");
        b = player(home, "Beta");
        c = player(home, "Gamma");
        d = player(home, "Delta");
        x = player(away, "Echo");
        y = player(away, "Foxtrot");
        Long match = db.queryForObject("""
                insert into matches(public_id,home_team_id,away_team_id,status,overs_per_innings)
                values (?,?,?,'live',?) returning id
                """, Long.class, id, home, away, overs);
        db.update("insert into match_runs(match_id,run_number,status) values (?,1,'live')", match);
    }

    private ResultActions start(long team, long striker, long partner) throws Exception {
        return mvc.perform(post(admin + "/innings").with(user("admin").roles("ADMIN"))
                .contentType(APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                        "battingTeamId", team, "strikerId", striker, "nonStrikerId", partner))));
    }

    private void open(long team, long striker, long partner) throws Exception {
        String result = start(team, striker, partner).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var scores = json.readTree(result).get("innings");
        innings = scores.get(scores.size() - 1).get("inningsId").asLong();
    }

    private ResultActions ball(int seq, long bowler, Object... fields) throws Exception {
        var body = new java.util.HashMap<String, Object>();
        body.put("expectedSeq", seq);
        body.put("bowlerId", bowler);
        for (int i = 0; i < fields.length; i += 2) body.put((String) fields[i], fields[i+1]);
        return mvc.perform(post(admin + "/innings/" + innings + "/balls")
                .with(user("admin").roles("ADMIN")).contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    private String fanToken(String name) throws Exception {
        var request = Map.of("name", name, "email", UUID.randomUUID() + "@example.org",
                "password", UUID.randomUUID().toString());
        var body = mvc.perform(post("/api/auth/signup").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(request))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asString();
    }

    private ResultActions chat(String token, String text) throws Exception {
        return mvc.perform(post(read + "/chat").header("Authorization", token)
                .contentType(APPLICATION_JSON).content(json.writeValueAsString(Map.of("text", text))));
    }

    @Test
    void chatRequiresAFanAndRejectsInvalidOrAbusiveMessages() throws Exception {
        fixture(1);
        var token = fanToken("Mira");
        mvc.perform(post(read + "/chat")).andExpect(status().isUnauthorized());
        mvc.perform(post(read + "/chat").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        chat(token, "  ").andExpect(status().isBadRequest());
        chat(token, "x".repeat(501)).andExpect(status().isBadRequest());
        chat(token, "you are worthless").andExpect(status().isUnprocessableEntity());
        mvc.perform(get(read + "/chat")).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(read + "/chat?since=-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/matches/unknown/chat")).andExpect(status().isNotFound());
    }

    @Test
    void chatRateLimitAppliesToParallelRequestsWithoutAffectingOtherFans() throws Exception {
        fixture(1);
        var token = fanToken("Mira");
        var other = fanToken("Ravi");
        var barrier = new CyclicBarrier(7);
        try (var pool = Executors.newFixedThreadPool(7)) {
            var requests = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
            for (int i = 0; i < 7; i++) {
                requests.add(pool.submit(() -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    return chat(token, "Good shot").andReturn().getResponse().getStatus();
                }));
            }
            var statuses = new java.util.ArrayList<Integer>();
            for (var request : requests) statuses.add(request.get(10, TimeUnit.SECONDS));
            assertThat(statuses).containsExactlyInAnyOrder(201, 201, 201, 201, 201, 429, 429);
        }
        chat(token, "Again").andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        chat(other, "Nice!").andExpect(status().isCreated());
        mvc.perform(get(read + "/chat")).andExpect(jsonPath("$.length()").value(6));
    }

    @Test
    void chatSocketIsMatchScopedModeratedAndResumable() throws Exception {
        fixture(1);
        open(home, a, b);
        var token = fanToken("Dev");
        String url = "ws://127.0.0.1:" + port + "/ws?chat=true&matchId=" + id;
        try (var client = java.net.http.HttpClient.newHttpClient()) {
            var listener = new Listener();
            var socket = client.newWebSocketBuilder().buildAsync(java.net.URI.create(url), listener)
                    .get(5, TimeUnit.SECONDS);
            long cursor;
            try {
                mvc.perform(post("/api/matches/demo/chat").header("Authorization", token)
                        .contentType(APPLICATION_JSON).content("{\"text\":\"Another match\"}"))
                        .andExpect(status().isCreated());
                ball(0, x).andExpect(status().isCreated());
                chat(token, "f.u.c.k you").andExpect(status().isUnprocessableEntity());
                var body = chat(token, "  Great shot!  ").andExpect(status().isCreated())
                        .andExpect(jsonPath("$.text").value("Great shot!"))
                        .andExpect(jsonPath("$.name").value("Dev")).andExpect(jsonPath("$.email").doesNotExist())
                        .andReturn().getResponse().getContentAsString();
                var message = json.readTree(listener.messages.poll(3, TimeUnit.SECONDS));
                assertThat(message.get("type").asString()).isEqualTo("chat");
                assertThat(message.get("matchId").asString()).isEqualTo(id);
                assertThat(message.get("text").asString()).isEqualTo("Great shot!");
                cursor = json.readTree(body).get("id").asLong();
                assertThat(message.get("id").asLong()).isEqualTo(cursor);
            } finally {
                socket.abort();
            }
            chat(token, "Next over").andExpect(status().isCreated());
            var reconnect = new Listener();
            var resumed = client.newWebSocketBuilder().buildAsync(java.net.URI.create(url + "&since=" + cursor),
                    reconnect).get(5, TimeUnit.SECONDS);
            try {
                assertThat(json.readTree(reconnect.messages.poll(3, TimeUnit.SECONDS)).get("text").asString())
                        .isEqualTo("Next over");
                mvc.perform(get(read + "/chat?since=" + cursor)).andExpect(jsonPath("$.length()").value(1))
                        .andExpect(jsonPath("$[0].text").value("Next over"));
                mvc.perform(get(read + "/chat?limit=1")).andExpect(jsonPath("$[0].text").value("Next over"));
                mvc.perform(get(read + "/chat")).andExpect(jsonPath("$.length()").value(2));
            } finally {
                resumed.abort();
            }
        }
    }

    private ResultActions pick(String token, int number, int over, String bucket) throws Exception {
        var body = Map.of("innings", number, "over", over, "bucket", bucket);
        return mvc.perform(post(read + "/predictions").header("Authorization", token)
                .contentType(APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    @Test
    void predictionWindowLocksEvenOnAnIllegalFirstDelivery() throws Exception {
        fixture(3);
        open(home, a, b);
        var fan = fanToken("Asha");
        mvc.perform(post(read + "/predictions")).andExpect(status().isUnauthorized());
        mvc.perform(post(read + "/predictions").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
        pick(fan, 1, 1, "11").andExpect(status().isBadRequest());
        pick(fan, 1, 0, "11+").andExpect(status().isBadRequest());
        pick(fan, 2, 1, "0-5").andExpect(status().isConflict());
        pick(fan, 1, 3, "0-5").andExpect(status().isConflict());
        ball(0, x, "wides", 1).andExpect(status().isCreated());
        pick(fan, 1, 1, "0-5").andExpect(status().isConflict());
        pick(fan, 1, 2, "6-10").andExpect(status().isCreated())
                .andExpect(jsonPath("$.over").value(2));
        pick(fan, 1, 2, "11+").andExpect(status().isConflict());
        var mine = read + "/predictions/me?innings=1&over=2&runId=" + db.queryForObject(
                "select r.id from match_runs r join matches m on r.match_id=m.id where m.public_id=?", Long.class, id);
        mvc.perform(get(mine)).andExpect(status().isUnauthorized());
        mvc.perform(get(mine).header("Authorization", fanToken("Other"))).andExpect(status().isNoContent());
        mvc.perform(get(mine).header("Authorization", fan)).andExpect(status().isOk())
                .andExpect(jsonPath("$.bucket").value("6-10")).andExpect(jsonPath("$.over").value(2));
        mvc.perform(get(read + "/leaderboard")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void concurrentPicksForOneFanPersistExactlyOnce() throws Exception {
        fixture(2);
        open(home, a, b);
        ball(0, x).andExpect(status().isCreated());
        String token = fanToken("Veer");
        var barrier = new CyclicBarrier(2);
        java.util.concurrent.Callable<Integer> attempt = () -> {
            barrier.await(5, TimeUnit.SECONDS);
            return pick(token, 1, 2, "11+").andReturn().getResponse().getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(attempt);
            var second = pool.submit(attempt);
            assertThat(java.util.List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
        assertThat(db.queryForObject("""
                select count(*) from predictions p join overs o on o.id=p.over_id where innings_id=?
                """, Integer.class, innings)).isEqualTo(1);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"5,10,3,0", "6,3,10,3", "10,3,10,3", "11,0,3,10"})
    void scoresAllBucketsAndIncludesExtras(int runs, int low, int middle, int high) throws Exception {
        fixture(2);
        open(home, a, b);
        pick(fanToken("Low"), 1, 1, "0-5").andExpect(status().isCreated());
        pick(fanToken("Middle"), 1, 1, "6-10").andExpect(status().isCreated());
        pick(fanToken("High"), 1, 1, "11+").andExpect(status().isCreated());
        ball(0, x, "wides", 1).andExpect(status().isCreated());
        for (int i = 1; i <= 5; i++) {
            int batch = Math.min(2, runs - 1);
            ball(i, x, "batRuns", batch).andExpect(status().isCreated());
            runs -= batch;
        }
        mvc.perform(get(read + "/leaderboard")).andExpect(jsonPath("$").isEmpty());
        ball(6, x).andExpect(status().isCreated());
        String board = mvc.perform(get(read + "/leaderboard")).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].points").value(10))
                .andExpect(jsonPath("$[0].correctPredictions").value(1))
                .andExpect(jsonPath("$[0].email").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        var points = new java.util.HashMap<String, Integer>();
        for (var row : json.readTree(board)) points.put(row.get("name").asString(), row.get("points").asInt());
        assertThat(points).isEqualTo(Map.of("Low", low, "Middle", middle, "High", high));
    }

    @Test
    void scoresPartialChaseAndAccumulatesAcrossInnings() throws Exception {
        fixture(1);
        open(home, a, b);
        String token = fanToken("Dev");
        pick(token, 1, 1, "0-5").andExpect(status().isCreated());
        for (int i = 0; i < 6; i++) ball(i, x).andExpect(status().isCreated());
        open(away, x, y);
        pick(token, 2, 1, "6-10").andExpect(status().isCreated());
        ball(6, a, "wides", 1).andExpect(status().isCreated());
        mvc.perform(get(read + "/leaderboard")).andExpect(jsonPath("$[0].points").value(13))
                .andExpect(jsonPath("$[0].totalPredictions").value(2))
                .andExpect(jsonPath("$[0].correctPredictions").value(1));
        pick(token, 2, 1, "11+").andExpect(status().isConflict());
    }

    @Test
    void leaderboardSocketPublishesSettledStandingsAndNextWindow() throws Exception {
        fixture(2);
        open(home, a, b);
        pick(fanToken("Mira"), 1, 1, "0-5").andExpect(status().isCreated());
        for (int i = 0; i < 5; i++) ball(i, x).andExpect(status().isCreated());
        var listener = new Listener();
        try (var client = java.net.http.HttpClient.newHttpClient()) {
            var uri = java.net.URI.create("ws://127.0.0.1:" + port + "/ws?matchId=" + id + "&leaderboard=true");
            var socket = client.newWebSocketBuilder().buildAsync(uri, listener).get(5, TimeUnit.SECONDS);
            try {
                var initial = json.readTree(listener.messages.poll(3, TimeUnit.SECONDS));
                assertThat(initial.get("next").get("over").asInt()).isEqualTo(2);
                assertThat(initial.get("leaderboard").size()).isZero();
                ball(5, x).andExpect(status().isCreated());
                var update = json.readTree(listener.messages.poll(3, TimeUnit.SECONDS));
                assertThat(update.get("type").asString()).isEqualTo("leaderboard");
                assertThat(update.get("leaderboard").get(0).get("name").asString()).isEqualTo("Mira");
                assertThat(update.get("leaderboard").get(0).get("points").asInt()).isEqualTo(10);
            } finally {
                socket.abort();
            }
        }
    }

    private ResultActions score() throws Exception {
        return mvc.perform(get(read + "/score").with(user("fan"))).andExpect(status().isOk());
    }

    @Test
    void scorecardValidatesAccessAndShowsOpenersBeforeTheFirstBall() throws Exception {
        fixture(2);
        mvc.perform(get(read + "/scorecard")).andExpect(status().isUnauthorized());
        mvc.perform(get(read + "/scorecard").with(user("fan")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.innings").isEmpty());
        open(home, a, b);
        String path = read + "/innings/" + innings + "/scorecard";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).with(user("fan").roles("FAN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.batting.length()").value(2))
                .andExpect(jsonPath("$.batting[0].batter.name").value("Alpha"))
                .andExpect(jsonPath("$.batting[0].strikeRate").doesNotExist())
                .andExpect(jsonPath("$.yetToBat.length()").value(2))
                .andExpect(jsonPath("$.partnerships[0].runs").value(0))
                .andExpect(jsonPath("$.overSummaries").isEmpty());
        mvc.perform(get(read + "/innings/0/scorecard").with(user("fan"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/matches/demo/innings/" + innings + "/scorecard").with(user("fan")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/missing/scorecard").with(user("fan"))).andExpect(status().isNotFound());
    }

    @Test
    void scorecardSeparatesBowlerChargesPartnershipsAndRunOuts() throws Exception {
        fixture(2);
        open(home, a, b);
        ball(0, x, "wides", 1).andExpect(status().isCreated());
        ball(1, x, "noBalls", 1, "batRuns", 4).andExpect(status().isCreated());
        ball(2, x, "batRuns", 1).andExpect(status().isCreated());
        ball(3, x, "byes", 2).andExpect(status().isCreated());
        ball(4, x, "legByes", 2, "penaltyRuns", 5).andExpect(status().isCreated());
        ball(5, x, "wicketType", "RUN_OUT", "dismissedPlayerId", a, "nextBatterId", c)
                .andExpect(status().isCreated());
        String path = read + "/innings/" + innings + "/scorecard";
        mvc.perform(get(path).with(user("fan"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.runs").value(16))
                .andExpect(jsonPath("$.overs").value("0.4"))
                .andExpect(jsonPath("$.runRate").value(24.0))
                .andExpect(jsonPath("$.extras.total").value(11))
                .andExpect(jsonPath("$.batting[0].runs").value(5))
                .andExpect(jsonPath("$.batting[0].ballsFaced").value(2))
                .andExpect(jsonPath("$.batting[0].strikeRate").value(250.0))
                .andExpect(jsonPath("$.batting[0].fours").value(1))
                .andExpect(jsonPath("$.batting[0].out").value(true))
                .andExpect(jsonPath("$.batting[2].ballsFaced").value(0))
                .andExpect(jsonPath("$.bowling[0].runsConceded").value(7))
                .andExpect(jsonPath("$.bowling[0].economy").value(10.5))
                .andExpect(jsonPath("$.bowling[0].wickets").value(0))
                .andExpect(jsonPath("$.partnerships[0].runs").value(16))
                .andExpect(jsonPath("$.partnerships[0].firstRuns").value(5))
                .andExpect(jsonPath("$.partnerships[1].unbroken").value(true))
                .andExpect(jsonPath("$.fallOfWickets[0].batter.id").value((int) a))
                .andExpect(jsonPath("$.fallOfWickets[0].score").value(16))
                .andExpect(jsonPath("$.fallOfWickets[0].creditedBowlerId").doesNotExist())
                .andExpect(jsonPath("$.overSummaries[0].deliveries").value(6))
                .andExpect(jsonPath("$.overSummaries[0].status").value("IN_PROGRESS"));
        ball(6, x, "wicketType", "BOWLED", "dismissedPlayerId", b, "nextBatterId", d)
                .andExpect(status().isCreated());
        ball(7, x, "batRuns", 6).andExpect(status().isCreated());
        for (int i = 8; i < 14; i++) ball(i, y).andExpect(status().isCreated());
        open(away, x, y);
        ball(14, a, "wicketType", "CAUGHT", "dismissedPlayerId", x).andExpect(status().isCreated());
        mvc.perform(get(read + "/scorecard").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lastSeq").value(15))
                .andExpect(jsonPath("$.winnerTeamId").value((int) home))
                .andExpect(jsonPath("$.innings[0].batting[3].sixes").value(1))
                .andExpect(jsonPath("$.innings[0].bowling[0].wickets").value(1))
                .andExpect(jsonPath("$.innings[0].bowling[1].maidens").value(1))
                .andExpect(jsonPath("$.innings[0].fallOfWickets[1].creditedBowlerId").value((int) x))
                .andExpect(jsonPath("$.innings[0].overSummaries[0].scoreAfter").value(22))
                .andExpect(jsonPath("$.innings[0].overSummaries[1].maiden").value(true))
                .andExpect(jsonPath("$.innings[1].target").value(23))
                .andExpect(jsonPath("$.innings[1].bowling[0].maidens").value(0))
                .andExpect(jsonPath("$.innings[1].partnerships.length()").value(1));
    }

    @Test
    void extrasFreeHitsWicketsRotationAndChase() throws Exception {
        fixture(2);
        open(home, a, b);
        ball(0, x, "batRuns", 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.innings[0].strikerId").value((int) b));
        ball(1, x, "wides", 2).andExpect(jsonPath("$.innings[0].strikerId").value((int) a));
        ball(2, x, "noBalls", 1, "batRuns", 4).andExpect(jsonPath("$.innings[0].freeHit").value(true));
        ball(3, x, "wides", 1).andExpect(jsonPath("$.innings[0].freeHit").value(true));
        ball(4, x, "wicketType", "BOWLED", "dismissedPlayerId", a, "nextBatterId", c)
                .andExpect(status().isBadRequest());
        ball(4, x, "byes", 1).andExpect(jsonPath("$.innings[0].freeHit").value(false));
        ball(5, x, "legByes", 1).andExpect(status().isCreated());
        ball(6, x, "penaltyRuns", 5).andExpect(jsonPath("$.innings[0].strikerId").value((int) a));
        ball(7, x, "wicketType", "CAUGHT", "dismissedPlayerId", a, "nextBatterId", c)
                .andExpect(jsonPath("$.innings[0].strikerId").value((int) c));
        ball(8, x).andExpect(jsonPath("$.innings[0].overs").value("1.0"))
                .andExpect(jsonPath("$.innings[0].strikerId").value((int) b))
                .andExpect(jsonPath("$.innings[0].runs").value(16));
        assertThat(db.queryForObject("select status from overs where innings_id=? and over_number=1",
                String.class, innings)).isEqualTo("COMPLETED");
        ball(9, x).andExpect(status().isBadRequest());
        ball(9, y, "wicketType", "RUN_OUT", "dismissedPlayerId", c, "nextBatterId", a)
                .andExpect(status().isBadRequest());
        ball(9, y, "wicketType", "RUN_OUT", "dismissedPlayerId", c, "nextBatterId", d)
                .andExpect(jsonPath("$.innings[0].nonStrikerId").value((int) d));
        ball(10, y, "wicketType", "LBW", "dismissedPlayerId", b)
                .andExpect(jsonPath("$.innings[0].status").value("completed"));
        start(home, a, b).andExpect(status().isBadRequest());
        open(away, x, y);
        score().andExpect(jsonPath("$.innings[1].target").value(17));
        for (int i = 11; i < 14; i++) ball(i, a, "batRuns", 6).andExpect(status().isCreated());
        score().andExpect(jsonPath("$.winnerTeamId").value((int) away))
                .andExpect(jsonPath("$.status").value("completed")).andExpect(jsonPath("$.lastSeq").value(14));
        ball(14, a).andExpect(status().isConflict());
        mvc.perform(get(read + "/balls?after=9&limit=2").with(user("fan")))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].wicketType").value("RUN_OUT"))
                .andExpect(jsonPath("$[1].wicketsAfter").value(3));
    }

    @Test
    void rejectsInvalidOrUnauthorizedWritesAndPreservesSequence() throws Exception {
        fixture(1);
        mvc.perform(get(read + "/score")).andExpect(status().isUnauthorized());
        mvc.perform(post(admin + "/innings").with(user("fan"))).andExpect(status().isForbidden());
        mvc.perform(post(admin + "/innings/1/balls").with(user("fan"))).andExpect(status().isForbidden());
        start(home, a, a).andExpect(status().isBadRequest());
        start(home, a, x).andExpect(status().isBadRequest());
        open(home, a, b);
        start(home, a, b).andExpect(status().isConflict());
        ball(0, x, "wides", 1, "noBalls", 1).andExpect(status().isBadRequest());
        ball(0, x, "batRuns", -1).andExpect(status().isBadRequest());
        ball(0, x, "wicketType", "BOWLED", "dismissedPlayerId", a).andExpect(status().isBadRequest());
        ball(0, c).andExpect(status().isBadRequest());
        score().andExpect(jsonPath("$.lastSeq").value(0));
        ball(0, x).andExpect(status().isCreated());
        ball(0, x).andExpect(status().isConflict());
        ball(1, y).andExpect(status().isBadRequest());
        score().andExpect(jsonPath("$.lastSeq").value(1));
    }

    @Test
    void defendingSideWinsAndPartialOverCloses() throws Exception {
        fixture(1);
        open(home, a, b);
        ball(0, x, "batRuns", 4).andExpect(status().isCreated());
        for (int i = 1; i < 6; i++) ball(i, x).andExpect(status().isCreated());
        open(away, x, y);
        ball(6, a, "wides", 1, "wicketType", "STUMPED", "dismissedPlayerId", x)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.winnerTeamId").value((int) home))
                .andExpect(jsonPath("$.innings[1].legalBalls").value(0));
        assertThat(db.queryForObject("select status from overs where innings_id=? and over_number=1",
                String.class, innings)).isEqualTo("COMPLETED");
        mvc.perform(get(read).with(user("fan"))).andExpect(jsonPath("$.winnerTeamId").value((int) home));

    }

    @Test
    void concurrentRetriesCountOnceAndOversCanEndInATie() throws Exception {
        fixture(1);
        open(home, a, b);
        var barrier = new CyclicBarrier(2);
        java.util.concurrent.Callable<Integer> submit = () -> {
            barrier.await(5, TimeUnit.SECONDS);
            return ball(0, x).andReturn().getResponse().getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var one = pool.submit(submit);
            var two = pool.submit(submit);
            assertThat(java.util.List.of(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
        for (int i = 1; i < 6; i++) ball(i, x).andExpect(status().isCreated());
        open(away, x, y);
        ball(6, a, "dismissedPlayerId", x, "wicketType", "BOWLED").andExpect(status().isCreated());
        score().andExpect(jsonPath("$.status").value("completed"))
                .andExpect(jsonPath("$.winnerTeamId").doesNotExist())
                .andExpect(jsonPath("$.lastSeq").value(7));
        start(away, x, y).andExpect(status().isConflict());
    }
}
