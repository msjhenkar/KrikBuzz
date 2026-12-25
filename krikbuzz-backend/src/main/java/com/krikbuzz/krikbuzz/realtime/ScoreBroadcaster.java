package com.krikbuzz.krikbuzz.realtime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ScoreBroadcaster {
    private final SimpMessagingTemplate broker;

    @TransactionalEventListener
    public void broadcast(ScoreChanged change) {
        try {
            broker.convertAndSend("/topic/matches/" + change.publicId() + "/score",
                    java.util.Map.<String, String>of("type", "SCORE_CHANGED", "publicId", change.publicId()));
        } catch (RuntimeException error) {
            log.error("Could not broadcast committed match {}", change.publicId(), error);
        }
    }
}
