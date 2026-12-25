package com.krikbuzz.krikbuzz.realtime;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.junit.jupiter.api.Assertions.*;

@SpringJUnitConfig(ScoreEventPublisher.class)
@RecordApplicationEvents
class ScoreEventPublisherTest {
    @Autowired ScoreEventPublisher publisher;

    @Test
    void publishesOneEventForTheChangedMatch(ApplicationEvents events) {
        String publicId = "550e8400-e29b-41d4-a716-446655440000";
        publisher.scoreChanged(publicId);
        assertEquals(List.of(new ScoreChanged(publicId)), events.stream(ScoreChanged.class).toList());
    }

    @Test
    void missingMatchIdPublishesNothing(ApplicationEvents events) {
        assertThrows(IllegalArgumentException.class, () -> publisher.scoreChanged(null));
        assertThrows(IllegalArgumentException.class, () -> publisher.scoreChanged(" "));
        assertEquals(0, events.stream(ScoreChanged.class).count());
    }
}
