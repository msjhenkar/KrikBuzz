package com.krikbuzz.krikbuzz.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TokenResponse(String accessToken) {
    @JsonProperty("tokenType")
    public String tokenType() {
        return "Bearer";
    }

    @Override
    public String toString() {
        return "TokenResponse[redacted]";
    }
}
