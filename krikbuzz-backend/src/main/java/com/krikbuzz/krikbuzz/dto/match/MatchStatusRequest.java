package com.krikbuzz.krikbuzz.dto.match;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record MatchStatusRequest(
        @NotBlank @Pattern(regexp = "live|completed|abandoned") String status,
        @Positive Long winnerTeamId
) {
}
