package com.krikbuzz.krikbuzz.dto.match;

import java.time.Instant;

public record MatchResponse(String publicId, Long tournamentId, Long homeTeamId, Long awayTeamId,
                            Instant startsAt, String venue, String format, Integer oversPerInnings,
                            String status, Long winnerTeamId) {
}
