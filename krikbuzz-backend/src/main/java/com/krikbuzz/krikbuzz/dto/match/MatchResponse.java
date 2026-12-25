package com.krikbuzz.krikbuzz.dto.match;

import java.time.Instant;

public record MatchResponse(String publicId, Long homeTeamId, Long awayTeamId,
                            Instant startsAt, String format, Integer oversPerInnings,
                            String status, Long winnerTeamId) {
    @com.fasterxml.jackson.annotation.JsonProperty("id")
    public String id() { return publicId; }
}
