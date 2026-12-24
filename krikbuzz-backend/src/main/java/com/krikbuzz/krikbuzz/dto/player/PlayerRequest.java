package com.krikbuzz.krikbuzz.dto.player;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PlayerRequest(
        @NotBlank @Size(min = 2, max = 100) String name,
        @NotBlank @Pattern(regexp = "BATTER|BOWLER|ALL_ROUNDER|WICKET_KEEPER",
                message = "Expected BATTER, BOWLER, ALL_ROUNDER or WICKET_KEEPER") String role
) {
    public PlayerRequest {
        name = name == null ? null : name.strip();
        role = role == null ? null : role.strip();
    }
}
