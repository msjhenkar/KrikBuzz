package com.krikbuzz.krikbuzz.service;

import java.time.Duration;
import java.util.ArrayDeque;

// One rolling window per workload. Failed provider attempts also consume quota.
final class AiBudget {
    private static final long DAY = Duration.ofDays(1).toNanos();
    private static final long MINUTE = Duration.ofMinutes(1).toNanos();
    private final int dailyLimit;
    private final int minuteLimit;
    private final ArrayDeque<Long> day = new ArrayDeque<>();
    private final ArrayDeque<Long> minute = new ArrayDeque<>();
    private int active;

    AiBudget(int dailyLimit, int minuteLimit) {
        if (dailyLimit < 0 || minuteLimit < 0) throw new IllegalArgumentException("Negative AI limit");
        this.dailyLimit = dailyLimit;
        this.minuteLimit = minuteLimit;
    }

    int dailyLimit() { return dailyLimit; }

    synchronized boolean acquire() {
        return acquire(System.nanoTime());
    }

    synchronized boolean acquire(long now) {
        while (!day.isEmpty() && now - day.getFirst() >= DAY) day.removeFirst();
        while (!minute.isEmpty() && now - minute.getFirst() >= MINUTE) minute.removeFirst();
        if (active >= 2 || day.size() >= dailyLimit || minute.size() >= minuteLimit) return false;
        day.addLast(now);
        minute.addLast(now);
        active++;
        return true;
    }

    synchronized void release() {
        active--;
    }
}
