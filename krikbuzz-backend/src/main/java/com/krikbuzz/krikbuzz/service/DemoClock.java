package com.krikbuzz.krikbuzz.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "krikbuzz.simulator.enabled", matchIfMissing = true)
public class DemoClock {
    private final DemoSimulator simulator;

    private final com.krikbuzz.krikbuzz.realtime.BallSocket audience;

    @Scheduled(fixedRate = 2000)
    public void tick() {
        if (audience.hasViewer("demo")) simulator.advance("demo");
    }
}
