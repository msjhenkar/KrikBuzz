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
        "krikbuzz.simulator.enabled=false",
        "krikbuzz.ai.global-per-day=0", "krikbuzz.ai.moderation-per-day=100",
        "krikbuzz.ai.questions-per-day=100", "krikbuzz.ai.generation-per-day=100",
        "spring.flyway.user=${SPRING_DATASOURCE_USERNAME}",
        "spring.flyway.password=${SPRING_DATASOURCE_PASSWORD}",
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres",
        "spring.flyway.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres"
})
@EnabledIfEnvironmentVariable(named = "KRIKBUZZ_AUTH_TEST_PORT", matches = "[0-9]+")
@org.springframework.test.annotation.DirtiesContext
class OfflineAiPostgresTest {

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

    @Autowired JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Autowired JsonMapper json;
    private String fanToken(String name) throws Exception {
        var request = Map.of("name", name, "email", UUID.randomUUID() + "@example.org",
                "password", UUID.randomUUID().toString());
        var body = mvc.perform(post("/api/auth/signup").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(request))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asString();
    }

    @Autowired com.krikbuzz.krikbuzz.realtime.BallSocket audience;
    @Autowired com.krikbuzz.krikbuzz.service.CommentaryWorker worker;

    static final boolean probe = Boolean.getBoolean("offline.probe");
    static final java.util.concurrent.atomic.AtomicInteger requests = new java.util.concurrent.atomic.AtomicInteger();
    static com.sun.net.httpserver.HttpServer stub;

    @org.springframework.test.context.DynamicPropertySource
    static void configure(org.springframework.test.context.DynamicPropertyRegistry props) throws Exception {
        String schema = "offline_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:postgresql://127.0.0.1:" + System.getenv("KRIKBUZZ_AUTH_TEST_PORT")
                + "/postgres?currentSchema=" + schema;
        props.add("spring.datasource.url", () -> url);
        props.add("spring.flyway.url", () -> url);
        props.add("spring.flyway.schemas", () -> schema);
        stub = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        stub.createContext("/", exchange -> {
            try (exchange) {
                requests.incrementAndGet();
                exchange.sendResponseHeaders(500, -1);
            }
        });
        stub.start();
        props.add("krikbuzz.moderation.url", () -> probe ? "http://127.0.0.1:" + stub.getAddress().getPort() + "/completions" : "");
        props.add("krikbuzz.moderation.model", () -> probe ? "test-model" : "");
        props.add("krikbuzz.moderation.api-key", () -> probe ? "fake" : "");
    }

    @org.junit.jupiter.api.AfterAll
    static void stop() {
        if (stub != null) stub.stop(0);
    }

    private void fanActions(String token) throws Exception {
        for (String text : java.util.List.of("Nice shot", "you are worthless", "you are worthless after that terrible match today")) {
            mvc.perform(post("/api/matches/demo/chat").header("Authorization", token)
                    .contentType(APPLICATION_JSON).content(json.writeValueAsString(Map.of("text", text))))
                    .andExpect(status().is(text.equals("Nice shot") ? 201 : 422));
        }
        for (String question : java.util.List.of("Who is the top scorer?", "Who will win tomorrow?")) {
            mvc.perform(post("/api/matches/demo/ask").header("Authorization", token)
                    .contentType(APPLICATION_JSON).content(json.writeValueAsString(Map.of("question", question))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value(
                            org.hamcrest.Matchers.startsWith(question.contains("top") ? "Top scorer" : "I can't answer")));
        }
    }

    @Test
    void offlineDemo() throws Exception {
        var sockets = new java.util.ArrayList<java.net.http.WebSocket>();
        var listeners = new java.util.ArrayList<Listener>();
        var tokens = new java.util.ArrayList<String>();
        for (String name : java.util.List.of("Mira", "Arya", "Ravi", "Asha", "Amit", "Jaya")) tokens.add(fanToken(name));
        try (var client = java.net.http.HttpClient.newHttpClient();
             var pool = Executors.newVirtualThreadPerTaskExecutor();
             AutoCloseable disconnect = () -> sockets.forEach(java.net.http.WebSocket::abort)) {
            for (String token : tokens) {
                var listener = new Listener();
                listeners.add(listener);
                var socket = client.newWebSocketBuilder().buildAsync(java.net.URI.create(
                        "ws://127.0.0.1:" + port + "/ws?matchId=demo&since=0"), listener).get(5, TimeUnit.SECONDS);
                sockets.add(socket);
                socket.sendText("commentary", true).join();
            }
            for (int i = 0; i < 100 && !audience.wantsCommentary("demo"); i++) Thread.sleep(20);
            assertThat(audience.wantsCommentary("demo")).isTrue();
            demo.advance("demo");
            var barrier = new CyclicBarrier(tokens.size());
            var fans = tokens.stream().map(token -> pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                fanActions(token);
                return true;
            })).toList();
            for (int i = 0; i < 5; i++) demo.advance("demo");
            for (var fan : fans) assertThat(fan.get(30, TimeUnit.SECONDS)).isTrue();
            for (var listener : listeners) {
                for (int seq = 1; seq <= 6; seq++) {
                    var ball = json.readTree(listener.messages.poll(5, TimeUnit.SECONDS));
                    assertThat(ball.get("seq").asInt()).isEqualTo(seq);
                }
            }
            mvc.perform(get("/api/matches/demo/chat")).andExpect(jsonPath("$.length()").value(tokens.size()));
            for (int i = 0; i < 160 && db.queryForObject(
                    "select count(*) from innings where status='completed'", Integer.class) == 0; i++) {
                demo.advance("demo");
                if (i % 4 == 0) worker.comment();
                int legal = db.queryForObject("select max(legal_balls_after) from active_balls", Integer.class);
                if (legal == 29 || legal == 30 || legal == 60) {
                    worker.liveRecap();
                    worker.liveRecap();
                    int expected = legal / 30;
                    assertThat(db.queryForObject("select count(*) from live_innings_summaries", Integer.class))
                            .isEqualTo(expected);
                    if (expected > 0) {
                        mvc.perform(get("/api/matches/demo/commentary"))
                                .andExpect(jsonPath("$.liveRecaps[0].source").value(org.hamcrest.Matchers.startsWith("LOCAL")))
                                .andExpect(jsonPath("$.liveRecaps[0].overs").value(expected * 5))
                                .andExpect(jsonPath("$.liveRecaps[0].summary").value(
                                        org.hamcrest.Matchers.containsString("after " + expected * 5 + " overs")));
                    }
                }
            }
            worker.recap();
            for (int i = 0; i < 50 && db.queryForObject(
                    "select count(*) from commentaries where status='PENDING'", Integer.class) > 0; i++) worker.comment();
            mvc.perform(get("/api/matches/demo/commentary")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.lines[0].commentary").isNotEmpty())
                    .andExpect(jsonPath("$.liveRecaps").isEmpty())
                    .andExpect(jsonPath("$.recaps[0].source").value(org.hamcrest.Matchers.startsWith("LOCAL")))
                    .andExpect(jsonPath("$.recaps[0].summary").value(org.hamcrest.Matchers.containsString(" finished on ")))
                    .andExpect(jsonPath("$.recaps[0].highlights.length()").value(3));
            int lines = db.queryForObject("select count(*) from commentaries where status='COMPLETED'", Integer.class);
            assertThat(lines).isEqualTo(db.queryForObject("select count(*) from active_balls", Integer.class));
            assertThat(db.queryForObject("select count(*) from ai_daily_usage", Integer.class)).isZero();
            assertThat(requests.get()).isZero();
            System.out.printf("Offline demo probe=%s fans=%d lines=%d requests=%d%n", probe, tokens.size(), lines, requests.get());

        }
    }
}
