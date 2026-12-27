package com.krikbuzz.krikbuzz.realtime;

import com.krikbuzz.krikbuzz.service.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ViewerDemandTest {
    private final DemoSimulator simulator = mock(DemoSimulator.class);
    private final BallSocket hub = new BallSocket(mock(ChatService.class), mock(PredictionService.class),
            mock(ScoringService.class), new tools.jackson.databind.json.JsonMapper());
    private final DemoClock clock = new DemoClock(simulator, hub);

    private WebSocketSession connect(String id, boolean preview) {
        var session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn(id);
        when(session.isOpen()).thenReturn(true);
        when(session.getAttributes()).thenReturn(Map.of("matchId", "demo", "since", 0L, "preview", preview));
        hub.afterConnectionEstablished(session);
        return session;
    }

    @Test
    void onlyVisibleMatchViewersDriveTheSharedClock() {
        clock.tick();
        var preview = connect("home", true);
        hub.handleTextMessage(preview, new TextMessage("commentary"));
        clock.tick();
        verifyNoInteractions(simulator);
        var first = connect("first", false);
        var second = connect("second", false);
        clock.tick();
        assertThat(hub.wantsCommentary("demo")).isFalse();
        hub.handleTextMessage(first, new TextMessage("commentary"));
        assertThat(hub.wantsCommentary("demo")).isTrue();
        assertThat(hub.wantsCommentary("other")).isFalse();
        hub.handleTextMessage(first, new TextMessage("hidden"));
        assertThat(hub.wantsCommentary("demo")).isFalse();
        clock.tick();
        hub.afterConnectionClosed(second, CloseStatus.NORMAL);
        clock.tick();
        verify(simulator, times(2)).advance("demo");
        hub.handleTextMessage(first, new TextMessage("match"));
        clock.tick();
        verify(simulator, times(3)).advance("demo");
    }
}
