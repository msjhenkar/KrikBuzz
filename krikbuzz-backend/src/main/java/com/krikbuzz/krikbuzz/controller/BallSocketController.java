package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.realtime.BallSocket;
import com.krikbuzz.krikbuzz.service.MatchService;
import com.krikbuzz.krikbuzz.service.ChatService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.HttpRequestHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

@Configuration(proxyBeanMethods = false)
public class BallSocketController {
    @Bean
    SimpleUrlHandlerMapping ballSocketMapping(BallSocket socket, MatchService matches, ChatService chat) {
        var handshake = new DefaultHandshakeHandler();
        HttpRequestHandler connect = (request, response) -> {
            String matchId = request.getParameter("matchId");
            String cursor = request.getParameter("since");
            long since;
            try {
                since = cursor == null ? 0 : Long.parseLong(cursor);
            } catch (NumberFormatException invalid) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cursor");
            }
            if (matchId.isBlank() || since < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid match or cursor");
            }
            boolean chatStream = Boolean.parseBoolean(request.getParameter("chat"));
            boolean leaderboard = Boolean.parseBoolean(request.getParameter("leaderboard"));
            if (chatStream && leaderboard) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose one stream");
            matches.get(matchId);
            if (chatStream && cursor == null) since = chat.recentCursor(matchId, 50);
            handshake.doHandshake(new ServletServerHttpRequest(request), new ServletServerHttpResponse(response),
                    socket, Map.of("matchId", matchId, "since", since,
                            "leaderboard", leaderboard, "chat", chatStream,
                            "preview", Boolean.parseBoolean(request.getParameter("preview"))));
        };
        // Returning null lets the existing STOMP mapping handle bare /ws requests.
        return new SimpleUrlHandlerMapping(Map.of("/ws", connect), -1) {
            @Override
            protected Object getHandlerInternal(HttpServletRequest request) throws Exception {
                if (!request.getRequestURI().equals(request.getContextPath() + "/ws")
                        || request.getParameter("matchId") == null) return null;
                return super.getHandlerInternal(request);
            }
        };
    }
}
