package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.service.ChatLimiter;
import com.krikbuzz.krikbuzz.service.ChatModerator;
import com.krikbuzz.krikbuzz.service.ChatService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/matches/{publicId}/chat")
public class ChatController {
    public record Post(@NotBlank @Size(max = 500) String text) {}
    private final ChatService chat;
    private final ChatModerator moderator;
    private final ChatLimiter limiter;

    @PostMapping
    public ResponseEntity<?> post(@PathVariable String publicId, @AuthenticationPrincipal Jwt jwt,
                                  @Valid @RequestBody Post post) {
        long userId = Long.parseLong(jwt.getSubject());
        String text = post.text().strip();
        if (text.indexOf(0) >= 0) throw new ResponseStatusException(BAD_REQUEST, "Invalid chat text");
        long match = chat.match(publicId);
        long retry = limiter.retrySeconds(userId);
        if (retry > 0) {
            return ResponseEntity.status(TOO_MANY_REQUESTS).header(HttpHeaders.RETRY_AFTER, Long.toString(retry))
                    .body(Map.of("message", "Limit of 5 messages in 10 seconds", "retryAfter", retry));
        }
        // No database lock or transaction is held during inference.
        if (moderator.blocked(text)) {
            throw new ResponseStatusException(UNPROCESSABLE_CONTENT, "Message blocked. Keep chat respectful.");
        }
        return ResponseEntity.status(CREATED).body(chat.save(match, publicId, userId, text));
    }

    @GetMapping
    public List<ChatService.Message> history(@PathVariable String publicId, @RequestParam(required = false) Long since,
                                             @RequestParam(defaultValue = "50") int limit) {
        return chat.history(publicId, since == null ? chat.recentCursor(publicId, limit) : since, limit);
    }
}
