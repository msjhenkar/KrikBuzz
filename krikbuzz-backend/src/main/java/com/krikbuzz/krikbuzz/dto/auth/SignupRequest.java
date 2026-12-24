package com.krikbuzz.krikbuzz.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SignupRequest(
        @NotBlank String displayName,
        @NotBlank @Email String email,
        @NotBlank @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password
) {
    public SignupRequest {
        email = email == null ? null : email.trim();
    }

    @Override
    public String toString() {
        return "SignupRequest[redacted]";
    }
}
