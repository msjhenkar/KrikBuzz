package com.krikbuzz.krikbuzz.dto.tournament;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record TournamentRequest(
        @NotBlank @Size(min = 2, max = 100) String name,
        @NotNull LocalDate startsOn,
        @NotNull LocalDate endsOn
) {
    public TournamentRequest {
        name = name == null ? null : name.strip();
    }

    @AssertTrue(message = "End date must be on or after start date")
    public boolean isDateRangeValid() {
        return startsOn == null || endsOn == null || !endsOn.isBefore(startsOn);
    }
}
