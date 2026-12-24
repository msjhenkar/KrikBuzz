package com.krikbuzz.krikbuzz.dto.scoring;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record StartInningsRequest(@NotNull @Positive Long battingTeamId,
                                  @NotNull @Positive Long strikerId,
                                  @NotNull @Positive Long nonStrikerId) {
}
