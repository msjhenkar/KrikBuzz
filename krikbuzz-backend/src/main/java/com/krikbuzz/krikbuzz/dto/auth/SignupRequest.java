package com.krikbuzz.krikbuzz.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SignupRequest(
        @NotBlank(message = "Display name is required")
        @com.fasterxml.jackson.annotation.JsonAlias("name") String displayName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,


        @NotBlank(message = "Password is required")
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        String password
) {
    public SignupRequest {
        email = email == null ? null : email.trim();
    }

    @Override
    public String toString() {
        return "SignupRequest[redacted]";
    }
}
