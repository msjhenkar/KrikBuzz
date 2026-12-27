package com.krikbuzz.krikbuzz.dto.match;

import java.time.Instant;

public record MatchResponse(String publicId, Long homeTeamId, Long awayTeamId,
                            Instant startsAt, String format, Integer oversPerInnings,
                            String status, Long winnerTeamId,
                            String homeName, String homeCode, String awayName, String awayCode,
                            Long tossWinnerId, String tossDecision) {
    @com.fasterxml.jackson.annotation.JsonProperty("id")
    public String id() { return publicId; }
}
