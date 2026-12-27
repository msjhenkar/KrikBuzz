package com.krikbuzz.krikbuzz.realtime;

import com.krikbuzz.krikbuzz.service.PredictionService;
import com.krikbuzz.krikbuzz.service.ChatService;
import com.krikbuzz.krikbuzz.service.ScoringService;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
@Slf4j
public class BallSocket extends TextWebSocketHandler {
    private final ChatService chat;
    private final PredictionService predictions;
    private final ScoringService scoring;
    private final JsonMapper json;
    private final ConcurrentMap<String, Fan> fans = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        var fan = new Fan(session);
        // Register before replay so a commit racing the first read also wakes the writer.
        fans.put(session.getId(), fan);
        fan.signal(new Update());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        fans.remove(session.getId());
    }

    private enum View { HIDDEN, MATCH, COMMENTARY }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Fan fan = fans.get(session.getId());
        if (fan == null || !fan.viewer) return;
        switch (message.getPayload()) {
            case "hidden" -> fan.view = View.HIDDEN;
            case "match" -> fan.view = View.MATCH;
            case "commentary" -> fan.view = View.COMMENTARY;
        }
    }

    public boolean hasViewer(String match) {
        return fans.values().stream().anyMatch(fan -> fan.match.equals(match)
                && fan.view != View.HIDDEN && fan.session.isOpen());
    }

    public boolean wantsCommentary(String match) {
        return fans.values().stream().anyMatch(fan -> fan.match.equals(match)
                && fan.view == View.COMMENTARY && fan.session.isOpen());
    }

    @TransactionalEventListener
    public synchronized void committed(ScoreChanged change) {
        var update = new Update();
        fans.values().forEach(fan -> {
            if (!fan.chatStream && fan.match.equals(change.publicId()) && (!fan.leaderboard || change.predictionsChanged())) {
                fan.signal(update);
            }
        });
    }

    @TransactionalEventListener
    public synchronized void published(ChatService.ChatPublished message) {
        var update = new Update();
        fans.values().forEach(fan -> {
            if (fan.chatStream && fan.match.equals(message.matchId())) fan.signal(update);
        });
    }

    private record Frame(long seq, String payload) {}

    // Fans at the same cursor share one read and one serialization per commit.
    private class Update {
        private String snapshot;

        synchronized String leaderboard(String match) {
            if (snapshot == null) snapshot = json.writeValueAsString(predictions.board(match));
            return snapshot;
        }

        final ConcurrentMap<Long, List<Frame>> pages = new ConcurrentHashMap<>();
    }

    private class Fan {
        final WebSocketSession session;
        final String match;
        final boolean leaderboard;
        final boolean chatStream;
        final AtomicReference<Update> pending = new AtomicReference<>();
        final AtomicBoolean writing = new AtomicBoolean();
        final boolean viewer;
        volatile View view;
        long cursor;

        Fan(WebSocketSession session) {
            this.session = session;
            chatStream = Boolean.TRUE.equals(session.getAttributes().get("chat"));
            leaderboard = Boolean.TRUE.equals(session.getAttributes().get("leaderboard"));
            match = (String) session.getAttributes().get("matchId");
            viewer = !chatStream && !leaderboard && !Boolean.TRUE.equals(session.getAttributes().get("preview"));
            view = viewer ? View.MATCH : View.HIDDEN;
            cursor = (long) session.getAttributes().get("since");
        }

        void signal(Update update) {
            pending.set(update);
            startWriter();
        }

        void startWriter() {
            if (writing.compareAndSet(false, true)) Thread.startVirtualThread(this::send);
        }

        void send() {
            try {
                Update update;
                while (session.isOpen() && (update = pending.getAndSet(null)) != null) {
                    if (leaderboard) {
                        session.sendMessage(new TextMessage(update.leaderboard(match)));
                        continue;
                    }
                    // Only the first page is shared. Long replays use bounded private pages.
                    var page = update.pages.computeIfAbsent(cursor, this::load);
                    while (session.isOpen()) {
                        for (var frame : page) {
                            session.sendMessage(new TextMessage(frame.payload()));
                            cursor = frame.seq();
                        }
                        if (page.size() < 100) break;
                        page = load(cursor);
                    }
                }
            } catch (Exception failure) {
                fans.remove(session.getId());
                log.warn("Match stream interrupted for {}", match, failure);
                try {
                    session.close(CloseStatus.SERVER_ERROR);
                } catch (IOException ignored) {
                    // Transport already closed.
                }
            } finally {
                writing.set(false);
                if (pending.get() != null && session.isOpen()) startWriter();
            }
        }

        List<Frame> load(long since) {
            if (chatStream) {
                return chat.history(match, since, 100).stream()
                        .map(message -> new Frame(message.id(), json.writeValueAsString(message))).toList();
            }
            return scoring.history(match, since, 100).stream()
                    .map(ball -> new Frame(ball.seq(), json.writeValueAsString(ball))).toList();
        }
    }
}
