package com.krikbuzz.krikbuzz.dto.scoring;

public record InningsScore(Long inningsId, int inningsNumber, Long battingTeamId, String status,
                           Integer target, long runs, long wickets, long legalBalls, String overs,
                           Long strikerId, Long nonStrikerId, Long currentBowlerId, boolean freeHit, Integer ballLimit, boolean revised) {
}
