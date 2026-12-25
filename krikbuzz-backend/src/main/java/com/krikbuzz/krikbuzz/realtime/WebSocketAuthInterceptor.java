package com.krikbuzz.krikbuzz.realtime;

import com.krikbuzz.krikbuzz.security.JwtService;
import java.time.Instant;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WebSocketAuthInterceptor implements ChannelInterceptor {
    private static final Pattern SCORE_TOPIC = Pattern.compile(
            "/topic/matches/[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}/score");

    private final JwtService jwtService;
    private final JwtAuthenticationConverter roleConverter;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            throw new BadCredentialsException("Invalid STOMP message");
        }
        var command = accessor.getCommand();
        if (command == null && accessor.getMessageType() == SimpMessageType.HEARTBEAT) {
            return message;
        }
        switch (command) {
            case CONNECT, STOMP -> authenticate(accessor);
            case SUBSCRIBE -> authorizeSubscription(accessor);
            case UNSUBSCRIBE, DISCONNECT -> { /* Allow session cleanup. */ }
            case null, default -> throw new AccessDeniedException("Client command not allowed");
        }
        return message;
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        if (!(accessor.getUser() instanceof JwtAuthenticationToken user) || !user.isAuthenticated()) {
            throw new AccessDeniedException("Authenticated session required");
        }
        var expiresAt = user.getToken().getExpiresAt();
        if (expiresAt == null || !expiresAt.isAfter(Instant.now())) {
            throw new AccessDeniedException("Session expired");
        }
        // Like GET /score, any authenticated viewer can follow a match.
        String destination = accessor.getDestination();
        if (destination == null || !SCORE_TOPIC.matcher(destination).matches()) {
            throw new AccessDeniedException("Invalid score subscription");
        }
    }

    private void authenticate(StompHeaderAccessor accessor) {
        var headers = accessor.getNativeHeader("Authorization");
        if (headers == null || headers.size() != 1) {
            throw new BadCredentialsException("Expected one Authorization header");
        }
        String header = headers.getFirst();
        if (header == null || !header.startsWith("Bearer ")) {
            throw new BadCredentialsException("Invalid Authorization header");
        }
        String token = header.substring("Bearer ".length());
        if (token.isBlank()) {
            throw new BadCredentialsException("Missing JWT");
        }
        try {
            var jwt = jwtService.validateToken(token);
            accessor.setUser(roleConverter.convert(jwt));
        } catch (JwtException ex) {
            throw new BadCredentialsException("Invalid or expired JWT", ex);
        }
    }
}
