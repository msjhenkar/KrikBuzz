package com.krikbuzz.krikbuzz.dto.team;

import java.time.Instant;

public record TeamResponse(Long id, String name, String shortName, String logoUrl, Long managerId, Instant createdAt) {

}
