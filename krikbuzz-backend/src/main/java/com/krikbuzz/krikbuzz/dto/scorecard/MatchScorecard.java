package com.krikbuzz.krikbuzz.dto.scorecard;

import java.math.BigDecimal;
import java.util.List;

public record MatchScorecard(String publicId, String status, long lastSeq, Long winnerTeamId,
                             List<InningsCard> innings) {
    public record InningsCard(Long inningsId, int inningsNumber, String status, Long battingTeamId,
                              String battingTeam, String bowlingTeam, Integer target, long runs,
                              long wickets, long legalBalls, String overs, BigDecimal runRate,
                              Extras extras, List<Batting> batting, List<Participant> yetToBat,
                              List<Bowling> bowling, List<Partnership> partnerships,
                              List<Wicket> fallOfWickets, List<OverSummary> overSummaries,
                              Participant striker, Participant nonStriker) {}

    public record Participant(Long id, String name) {}

    public record Extras(long wides, long noBalls, long byes, long legByes, long penaltyRuns, long total) {}

    public record Batting(Participant batter, long runs, int ballsFaced, int fours, int sixes,
                          BigDecimal strikeRate, boolean out, String dismissal, Long creditedBowlerId) {}

    public record Bowling(Participant bowler, int legalBalls, String overs, int maidens,
                          long runsConceded, int wickets, long wides, long noBalls, BigDecimal economy) {}

    public record Partnership(int number, Participant first, Participant second, long firstRuns,
                              long secondRuns, long extras, long runs, int legalBalls, boolean unbroken) {}

    public record Wicket(long number, Participant batter, String type, Long creditedBowlerId,
                         long score, String overs, long seq) {}

    public record OverSummary(int overNumber, Participant bowler, String status, int deliveries,
                              int legalBalls, long runs, long extras, int wickets, boolean maiden,
                              long scoreAfter, long wicketsAfter) {}
}
