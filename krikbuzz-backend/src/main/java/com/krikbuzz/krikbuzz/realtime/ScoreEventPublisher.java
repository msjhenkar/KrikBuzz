package com.krikbuzz.krikbuzz.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ScoreEventPublisher {
    private final ApplicationEventPublisher events;

    public void delivery(String publicId, boolean predictionsChanged) {
        events.publishEvent(new ScoreChanged(publicId, predictionsChanged));
    }

    public void scoreChanged(String publicId) {
        events.publishEvent(new ScoreChanged(publicId));
    }
}
