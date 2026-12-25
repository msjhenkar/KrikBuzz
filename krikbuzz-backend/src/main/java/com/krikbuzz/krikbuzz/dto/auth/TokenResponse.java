package com.krikbuzz.krikbuzz.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.krikbuzz.krikbuzz.enums.Role;

public record TokenResponse(String token, AuthUser user) {
    public record AuthUser(Long id, String name, String email, Role role) {}

    public TokenResponse(String token, UserResponse profile) {
        this(token, new AuthUser(profile.id(), profile.displayName(), profile.email(), profile.role()));
    }

    // Preserve the original login and signup fields for existing clients.
    @JsonProperty("accessToken") public String accessToken() { return token; }
    @JsonProperty("tokenType") public String tokenType() { return "Bearer"; }
    @JsonProperty("id") public Long id() { return user.id(); }
    @JsonProperty("email") public String email() { return user.email(); }
    @JsonProperty("displayName") public String displayName() { return user.name(); }
    @JsonProperty("role") public Role role() { return user.role(); }

    @Override
    public String toString() {
        return "TokenResponse[redacted]";
    }
}
