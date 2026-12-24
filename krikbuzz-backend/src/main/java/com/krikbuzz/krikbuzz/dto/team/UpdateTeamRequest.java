package com.krikbuzz.krikbuzz.dto.team;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

public record UpdateTeamRequest(
        @NotBlank(message = "Team name is required")
        @Size(min = 2, max = 100, message = "Team name must be between 2 and 100 characters")
        String name,

        @NotBlank(message = "short name is required")
        @Pattern(regexp = "^[a-zA-Z0-9]+$",
                message = "Short name must contain only letters and numbers")
        @Size(min = 2, max = 10, message = "short name must be between 2 and 10 characters")
        String shortName,

        @URL(regexp = "(?i)^https?://.*", message = "Logo URL must be an HTTP or HTTPS URL")
        @Size(max = 2048, message = "Logo URL is too long")
        String logoUrl
) {
    public UpdateTeamRequest {
        name = name == null ? null : name.strip();
        shortName = shortName == null ? null : shortName.strip();
        logoUrl = logoUrl == null || logoUrl.isBlank()
                ? null : logoUrl.strip();
    }
}
