package com.krikbuzz.krikbuzz.service;

import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class DemoOutcomes {
    public record Outcome(int runs, int wides, int noBalls, boolean wicket) {}

    public Outcome next(boolean freeHit) {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 3) return new Outcome(0, 1, 0, false);
        if (roll < 4) return new Outcome(0, 0, 1, false);
        if (roll < 9 && !freeHit) return new Outcome(0, 0, 0, true);
        int runs = roll < 35 ? 0 : roll < 70 ? 1 : roll < 83 ? 2 : roll < 95 ? 4 : 6;
        return new Outcome(runs, 0, 0, false);
    }
}
