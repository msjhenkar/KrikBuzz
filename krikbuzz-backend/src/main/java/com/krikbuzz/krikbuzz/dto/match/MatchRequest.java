package com.krikbuzz.krikbuzz.dto.match;

import jakarta.validation.constraints.*;
import java.time.Instant;

public record MatchRequest(
        @Positive Long tournamentId,
        @NotNull @Positive Long homeTeamId,
        @NotNull @Positive Long awayTeamId,
        @NotNull @Future Instant startsAt,
        @NotBlank @Size(max = 200) String venue,
        @NotBlank @Size(max = 30) String format,
        @NotNull @Positive Integer oversPerInnings
) {
    public MatchRequest {
        venue = venue == null ? null : venue.strip();
        format = format == null ? null : format.strip();
    }

    @AssertTrue(message = "Home and away teams must be different")
    public boolean isTeamSelectionValid() {
        return homeTeamId == null || !homeTeamId.equals(awayTeamId);
    }
}
