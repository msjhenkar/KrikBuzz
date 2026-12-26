package com.krikbuzz.krikbuzz.service;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.function.LongSupplier;
import org.springframework.stereotype.Component;

@Component
public class ChatLimiter {
    private static final long WINDOW = Duration.ofSeconds(10).toNanos();
    private final LongSupplier time;
    // Ordered by last admitted request so inactive accounts expire without a timer.
    private final LinkedHashMap<Long, ArrayDeque<Long>> attempts = new LinkedHashMap<>();

    public ChatLimiter() { this(System::nanoTime); }

    ChatLimiter(LongSupplier time) { this.time = time; }

    public synchronized long retrySeconds(long userId) {
        long now = time.getAsLong();
        while (!attempts.isEmpty() && now - attempts.firstEntry().getValue().getLast() >= WINDOW) {
            attempts.pollFirstEntry();
        }
        var times = attempts.get(userId);
        if (times == null) times = new ArrayDeque<>(5);
        while (!times.isEmpty() && now - times.getFirst() >= WINDOW) times.removeFirst();
        if (times.size() >= 5) return Math.ceilDiv(WINDOW - (now - times.getFirst()), 1_000_000_000L);
        times.addLast(now);
        attempts.putLast(userId, times);
        return 0;
    }
}
