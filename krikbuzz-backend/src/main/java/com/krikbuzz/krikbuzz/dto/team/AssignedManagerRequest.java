package com.krikbuzz.krikbuzz.dto.team;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AssignedManagerRequest(

        @NotNull(message = "Manager ID is required")
        @Positive(message = "Manager ID must be a positive number")
        Long managerId
) {
}
