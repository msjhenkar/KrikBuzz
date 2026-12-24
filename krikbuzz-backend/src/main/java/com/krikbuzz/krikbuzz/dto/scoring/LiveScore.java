package com.krikbuzz.krikbuzz.dto.scoring;

import java.util.List;

public record LiveScore(String publicId, String status, long lastSeq, Long winnerTeamId,
                        List<InningsScore> innings) {
}
