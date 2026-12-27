package com.krikbuzz.krikbuzz.dto.scoring;

import com.krikbuzz.krikbuzz.entity.Ball;

public record DeliveryResponse(long seq, Long inningsId, int overNumber, int sequenceNumber,
                               Long strikerId, Long nonStrikerId, Long bowlerId, int batRuns,
                               int wides, int noBalls, int byes, int legByes, int penaltyRuns,
                               boolean legal, Long dismissedPlayerId, String wicketType,
                               long scoreAfter, long wicketsAfter, long legalBallsAfter,
                               Long runId, long runNumber, int inningsNumber, Long battingTeamId) {
    @com.fasterxml.jackson.annotation.JsonProperty("type")
    public String type() { return "ball"; }

    public static DeliveryResponse from(Ball ball) {
        var innings = ball.getOver().getInnings();
        var run = innings.getMatchRun();
        return new DeliveryResponse(ball.getSeq(), ball.getOver().getInnings().getId(),
                ball.getOver().getOverNumber(), ball.getSequenceNumber(), ball.getStriker().getId(),
                ball.getNonStriker().getId(), ball.getBowler().getId(), ball.getBatRuns(), ball.getWides(),
                ball.getNoBalls(), ball.getByes(), ball.getLegByes(), ball.getPenaltyRuns(), ball.isLegal(),
                ball.getDismissedPlayer() == null ? null : ball.getDismissedPlayer().getId(),
                ball.getWicketType(), ball.getScoreAfter(), ball.getWicketsAfter(), ball.getLegalBallsAfter(),
                run.getId(), run.getRunNumber(), innings.getInningsNumber(),
                "home".equals(innings.getBattingSide()) ? run.getHomeTeamId() : run.getAwayTeamId());
    }
}
