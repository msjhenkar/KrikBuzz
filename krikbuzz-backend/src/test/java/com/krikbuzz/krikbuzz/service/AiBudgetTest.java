package com.krikbuzz.krikbuzz.service;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class AiBudgetTest {
    @Test
    void limitsConcurrentCallsAndRollingWindows() {
        var budget = new AiBudget(4, 3);
        assertThat(budget.acquire(0)).isTrue();
        assertThat(budget.acquire(0)).isTrue();
        assertThat(budget.acquire(0)).isFalse();
        budget.release();
        assertThat(budget.acquire(0)).isTrue();
        budget.release();
        assertThat(budget.acquire(1)).isFalse();
        assertThat(budget.acquire(Duration.ofMinutes(1).toNanos())).isTrue();
        budget.release();
        assertThat(budget.acquire(Duration.ofHours(23).toNanos())).isFalse();
        assertThat(budget.acquire(Duration.ofDays(1).toNanos())).isTrue();
    }
}
