package com.krikbuzz.krikbuzz.dto.tournament;

import java.time.LocalDate;

public record TournamentResponse(Long id, String name, LocalDate startsOn, LocalDate endsOn) {
}
