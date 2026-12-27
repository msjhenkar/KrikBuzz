package com.krikbuzz.krikbuzz.service;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.mockito.Mockito.*;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.*;

class ChatModerationTest {
    private final JsonMapper json = JsonMapper.builder().build();
    private final AiQuota quota = mock(AiQuota.class);
    private final ChatModerator local = new ChatModerator(json, quota, "", "", "", 1000, 0, 0);

    @Test
    void slidingWindowExpiresEachAttemptIndividually() {
        var now = new AtomicLong();
        var limiter = new ChatLimiter(now::get);
        for (int i = 0; i < 5; i++) {
            now.set(i * 1_000_000_000L);
            assertThat(limiter.retrySeconds(1)).isZero();
        }
        assertThat(limiter.retrySeconds(1)).isEqualTo(6);
        assertThat(limiter.retrySeconds(2)).isZero();
        now.set(9_999_999_999L);
        assertThat(limiter.retrySeconds(1)).isEqualTo(1);
        now.incrementAndGet();
        assertThat(limiter.retrySeconds(1)).isZero();
        assertThat(limiter.retrySeconds(1)).isEqualTo(1);
        now.addAndGet(1_000_000_000L);
        assertThat(limiter.retrySeconds(1)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"F.u.c.k you", "what an IDIOT", "You are worthles", "I will hurt you",
            "go die", "STFU", "f*** you", "chutiya", "you are a waste of space", "f\u200buck off"})
    void detectsAbuse(String text) {
        assertThat(local.blocked(text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"What a killer delivery!", "you are amazing", "Poor fielding today", "A bit challenging",
            "What a six!", "Kya baat hai", "India needs 11+ runs", "He beat the bat"})
    void allowsMatchTalk(String text) {
        assertThat(local.blocked(text)).isFalse();
    }

    @Test
    void configuredModelDecidesAndUnexpectedResponsesFailClosed() throws Exception {
        var response = new AtomicReference<>("BLOCK");
        var received = new AtomicReference<String>();
        var auth = new AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/completions", exchange -> {
            try (exchange) {
                auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
                received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] body = ("{\"choices\":[{\"message\":{\"content\":\"" + response.get()
                        + "\"}}]}").getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var model = new ChatModerator(json, quota, "http://127.0.0.1:" + server.getAddress().getPort()
                    + "/completions", "test-model", "test-key", 3, 0, 0);
            assertThat(model.complete("commentary", "ball").text()).isEmpty();
            assertThat(model.questionIntent("question", "test").text()).isEmpty();
            assertThat(received.get()).isNull();
            assertThat(model.blocked("Nice shot")).isFalse();
            assertThat(model.blocked("you are worthless")).isTrue();
            assertThat(received.get()).isNull();
            String uncertain = "you are worthless after that terrible match today";
            when(quota.reserve(AiQuota.Work.MODERATION, 3)).thenReturn(true);
            assertThat(model.blocked(uncertain)).isTrue();
            assertThat(auth.get()).isEqualTo("Bearer test-key");
            var input = json.readTree(received.get());
            assertThat(input.get("max_tokens").asInt()).isEqualTo(128);
            assertThat(input.get("model").asString()).isEqualTo("test-model");
            assertThat(input.get("messages").get(1).get("content").asString())
                    .isEqualTo(uncertain);
            response.set("ALLOW");
            assertThat(model.blocked(uncertain)).isFalse();
            response.set("unknown");
            assertThat(model.blocked(uncertain)).isTrue();
            response.set("ALLOW");
            received.set(null);
            assertThat(model.blocked(uncertain)).isTrue();
            assertThat(model.blocked("Nice shot")).isFalse();
            assertThat(received.get()).isNull();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void oversizedInputsNeverReserveQuota() {
        var model = new ChatModerator(json, quota, "http://localhost:1234", "test", "", 1, 1, 1);
        assertThat(model.questionIntent("intent", "a".repeat(301)).text()).isEmpty();
        assertThat(model.complete("summary", "x".repeat(1025)).text()).isEmpty();
        assertThat(model.complete("x".repeat(769), "ball").text()).isEmpty();
        assertThat(model.blocked("a".repeat(501))).isTrue();
        verifyNoInteractions(quota);
    }
}
