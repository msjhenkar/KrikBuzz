package com.krikbuzz.krikbuzz.dto.player;

import java.time.Instant;

public record PlayerResponse(Long id, String name, String role, Instant createdAt) {
}
