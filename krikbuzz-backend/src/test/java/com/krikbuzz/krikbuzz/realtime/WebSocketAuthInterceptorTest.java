package com.krikbuzz.krikbuzz.realtime;

import com.krikbuzz.krikbuzz.security.JwtService;
import com.krikbuzz.krikbuzz.security.SecurityConfig;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketAuthInterceptorTest {
    private final JwtService service = new JwtService(null, token -> {
        if (!"valid".equals(token)) throw new JwtException("Rejected");
        return Jwt.withTokenValue(token).header("alg", "HS256")
                .expiresAt(Instant.now().plusSeconds(900)).subject("25").claim("role", "ADMIN").build();
    });
    private final WebSocketAuthInterceptor interceptor =
            new WebSocketAuthInterceptor(service, new SecurityConfig().roleConverter());

    private static final String TOPIC = "/topic/matches/12345678-1234-4321-8123-123456789abc/score";

    private void frame(StompCommand command, String destination, Authentication user) {
        var accessor = command == null ? StompHeaderAccessor.createForHeartbeat()
                : StompHeaderAccessor.create(command);
        if (destination != null) accessor.setDestination(destination);
        if (user != null) accessor.setUser(user);
        check(accessor);
    }

    @Test
    void permitsExactScoreTopicAndLifecycleFrames() {
        var user = (Authentication) send(StompCommand.CONNECT, "Bearer valid").getUser();
        frame(StompCommand.SUBSCRIBE, TOPIC, user);
        frame(StompCommand.UNSUBSCRIBE, null, user);
        frame(null, null, user);
        frame(StompCommand.DISCONNECT, null, null);
    }

    @Test
    void deniesUntrustedSubscriptionsAndClientPublishingEvenForAdmins() {
        var user = (Authentication) send(StompCommand.CONNECT, "Bearer valid").getUser();
        assertThrows(AccessDeniedException.class, () -> frame(StompCommand.SUBSCRIBE, TOPIC, null));
        for (String path : new String[]{null, "/topic/**", "/topic/matches/*/score",
                "/topic/matches/abc/score", TOPIC + "/extra", "/queue/private"}) {
            assertThrows(AccessDeniedException.class, () -> frame(StompCommand.SUBSCRIBE, path, user));
        }
        for (var command : new StompCommand[]{StompCommand.SEND, StompCommand.MESSAGE, StompCommand.ACK}) {
            assertThrows(AccessDeniedException.class, () -> frame(command, TOPIC, user));
        }
    }

    @Test
    void deniesNewSubscriptionsAfterExpiry() {
        var jwt = Jwt.withTokenValue("old").header("alg", "HS256").subject("25")
                .expiresAt(Instant.now().minusSeconds(10)).build();
        var user = new SecurityConfig().roleConverter().convert(jwt);
        assertThrows(AccessDeniedException.class, () -> frame(StompCommand.SUBSCRIBE, TOPIC, user));
    }

    private StompHeaderAccessor send(StompCommand command, String... headers) {
        var accessor = StompHeaderAccessor.create(command);
        for (String header : headers) accessor.addNativeHeader("Authorization", header);
        return check(accessor);
    }

    private StompHeaderAccessor check(StompHeaderAccessor accessor) {
        accessor.setLeaveMutable(true);
        var message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
        assertSame(message, interceptor.preSend(message, null));
        return accessor;
    }

    @Test
    void authenticatesBothConnectionCommandsUsingRestRoles() {
        for (var command : new StompCommand[]{StompCommand.CONNECT, StompCommand.STOMP}) {
            var user = assertInstanceOf(Authentication.class, send(command, "Bearer valid").getUser());
            assertTrue(user.isAuthenticated());
            assertEquals("25", user.getName());
            assertTrue(user.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));
        }
    }

    @Test
    void rejectsMissingDuplicateMalformedAndRejectedCredentials() {
        assertThrows(BadCredentialsException.class, () -> send(StompCommand.CONNECT));
        assertThrows(BadCredentialsException.class,
                () -> send(StompCommand.CONNECT, "Bearer valid", "Bearer valid"));
        for (String header : new String[]{"Basic valid", "Bearer ", "Bearer invalid"}) {
            assertThrows(BadCredentialsException.class, () -> send(StompCommand.CONNECT, header));
        }
    }
}
