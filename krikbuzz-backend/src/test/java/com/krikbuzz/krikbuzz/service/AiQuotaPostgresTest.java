package com.krikbuzz.krikbuzz.service;

import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "krikbuzz.ai.global-per-day=5",
        "krikbuzz.moderation.url=", "krikbuzz.moderation.model=", "krikbuzz.moderation.api-key=",
        "spring.flyway.user=${SPRING_DATASOURCE_USERNAME}",
        "spring.flyway.password=${SPRING_DATASOURCE_PASSWORD}",
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres",
        "spring.flyway.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres"
})
@EnabledIfEnvironmentVariable(named = "KRIKBUZZ_AUTH_TEST_PORT", matches = "[0-9]+")
@org.springframework.test.annotation.DirtiesContext
class AiQuotaPostgresTest {
    @Autowired AiQuota quota;
    @Autowired JdbcTemplate db;
    @Autowired PlatformTransactionManager transactions;

    @Test
    void survivesRollbackAndSharesLimitsAcrossCallers() throws Exception {
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            assertThat(quota.reserve(AiQuota.Work.MODERATION, 1)).isTrue();
            tx.setRollbackOnly();
        });
        var restarted = new AiQuota(db, 5);
        assertThat(restarted.reserve(AiQuota.Work.MODERATION, 1)).isFalse();
        try (var pool = Executors.newFixedThreadPool(6)) {
            var calls = IntStream.range(0, 16).mapToObj(i -> pool.submit(() -> i % 2 == 0
                    ? quota.reserve(AiQuota.Work.GENERATION, 10)
                    : restarted.reserve(AiQuota.Work.QUESTIONS, 10))).toList();
            int accepted = 0;
            for (var call : calls) if (call.get(10, TimeUnit.SECONDS)) accepted++;
            assertThat(accepted).isEqualTo(4);
            var usage = quota.today();
            assertThat(usage.used()).isEqualTo(5);
            assertThat(usage.remaining()).isZero();
            assertThat(usage.questions() + usage.summaries()).isEqualTo(4);
            assertThat(usage.moderation()).isOne();
        }
    }
}
