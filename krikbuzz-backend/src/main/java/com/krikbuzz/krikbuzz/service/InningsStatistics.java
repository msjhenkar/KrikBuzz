package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scorecard.MatchScorecard.*;
import com.krikbuzz.krikbuzz.entity.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

// One accumulator per innings, fed in match sequence order.
final class InningsStatistics {
    private final Map<Long, Batter> batters = new LinkedHashMap<>();
    private final Map<Long, Bowler> bowlers = new LinkedHashMap<>();
    private final List<Partnership> stands = new ArrayList<>();
    private final List<Wicket> wickets = new ArrayList<>();
    private final List<OverSummary> summaries = new ArrayList<>();
    private long wides, noBalls, byes, legByes, penalties;
    private Stand stand;
    private OverFigures over;

    void record(Ball ball) {
        Batter striker = batter(ball.getStriker());
        Batter partner = batter(ball.getNonStriker());
        Bowler bowler = bowlers.computeIfAbsent(ball.getBowler().getId(), id -> new Bowler(ball.getBowler()));
        if (stand == null) stand = new Stand(striker.player, partner.player);
        if (over == null || over.number != ball.getOver().getOverNumber()) {
            closeOver();
            over = new OverFigures(ball.getOver(), bowler);
        }

        wides += ball.getWides();
        noBalls += ball.getNoBalls();
        byes += ball.getByes();
        legByes += ball.getLegByes();
        penalties += ball.getPenaltyRuns();
        striker.runs += ball.getBatRuns();
        if (ball.getWides() == 0) striker.faced++;
        if (ball.getBatRuns() == 4) striker.fours++;
        if (ball.getBatRuns() == 6) striker.sixes++;

        long charged = (long) ball.getBatRuns() + ball.getWides() + ball.getNoBalls();
        bowler.conceded += charged;
        bowler.wides += ball.getWides();
        bowler.noBalls += ball.getNoBalls();
        if (ball.isLegal()) {
            bowler.legal++;
            stand.legal++;
            over.legal++;
        }
        if (striker.player.id().equals(stand.first.id())) stand.firstRuns += ball.getBatRuns();
        else stand.secondRuns += ball.getBatRuns();
        stand.extras += ball.getExtraRuns();
        over.last = ball;
        over.deliveries++;
        over.charged += charged;
        over.runs += (long) ball.getBatRuns() + ball.getExtraRuns();
        over.extras += ball.getExtraRuns();

        if (ball.getDismissedPlayer() != null) {
            Batter out = batter(ball.getDismissedPlayer());
            out.out = true;
            out.dismissal = ball.getWicketType();
            if (out.dismissal != null && !"RUN_OUT".equals(out.dismissal)) {
                out.credited = bowler.player.id();
                bowler.wickets++;
            }
            over.wickets++;
            wickets.add(new Wicket(ball.getWicketsAfter(), out.player, out.dismissal, out.credited,
                    ball.getScoreAfter(), notation(ball.getLegalBallsAfter()), ball.getSeq()));
            stands.add(stand.summary(stands.size() + 1, false));
            stand = null;
        }
    }

    InningsCard finish(Innings innings, Scorecard total, List<Player> squad) {
        closeOver();
        // Openers and incoming batters can be at the crease without facing a delivery.
        if (innings.getStriker() != null && innings.getNonStriker() != null) {
            var striker = batter(innings.getStriker());
            var partner = batter(innings.getNonStriker());
            if (stand == null && !striker.out && !partner.out) {
                stand = new Stand(striker.player, partner.player);
            }
        }
        if (stand != null) stands.add(stand.summary(stands.size() + 1, true));
        var remaining = squad.stream().filter(p -> !batters.containsKey(p.getId()))
                .map(InningsStatistics::participant).toList();
        var extras = new Extras(wides, noBalls, byes, legByes, penalties, wides + noBalls + byes + legByes + penalties);
        var match = innings.getMatch();
        boolean home = "home".equals(innings.getBattingSide());
        Team batting = home ? match.getHomeTeam() : match.getAwayTeam();
        Team bowling = home ? match.getAwayTeam() : match.getHomeTeam();
        return new InningsCard(innings.getId(), innings.getInningsNumber(), innings.getStatus(),
                total.getBattingTeamId(), batting.getName(), bowling.getName(), innings.getTarget(),
                total.getRuns(), total.getWickets(), total.getLegalBalls(), notation(total.getLegalBalls()),
                rate(total.getRuns(), 6, total.getLegalBalls()), extras,
                batters.values().stream().map(Batter::summary).toList(), remaining,
                bowlers.values().stream().map(Bowler::summary).toList(),
                List.copyOf(stands), List.copyOf(wickets), List.copyOf(summaries),
                "live".equals(innings.getStatus()) && innings.getStriker() != null ? participant(innings.getStriker()) : null,
                "live".equals(innings.getStatus()) && innings.getNonStriker() != null ? participant(innings.getNonStriker()) : null);
    }

    private Batter batter(Player player) {
        return batters.computeIfAbsent(player.getId(), id -> new Batter(player));
    }

    private void closeOver() {
        if (over == null) return;
        boolean maiden = over.legal == 6 && over.charged == 0;
        if (maiden) over.bowler.maidens++;
        summaries.add(new OverSummary(over.number, over.bowler.player, over.status, over.deliveries,
                over.legal, over.runs, over.extras, over.wickets, maiden,
                over.last.getScoreAfter(), over.last.getWicketsAfter()));
    }

    private static Participant participant(Player player) {
        return new Participant(player.getId(), player.getName());
    }

    private static String notation(long balls) {
        return balls / 6 + "." + balls % 6;
    }

    private static BigDecimal rate(long runs, int multiplier, long balls) {
        return balls == 0 ? null : BigDecimal.valueOf(runs).multiply(BigDecimal.valueOf(multiplier))
                .divide(BigDecimal.valueOf(balls), 2, RoundingMode.HALF_UP);
    }

    private static final class Batter {
        final Participant player;
        int faced, fours, sixes;
        long runs;
        boolean out;
        String dismissal;
        Long credited;

        Batter(Player player) {
            this.player = participant(player);
        }

        Batting summary() {
            return new Batting(player, runs, faced, fours, sixes, rate(runs, 100, faced), out, dismissal, credited);
        }
    }

    private static final class Bowler {
        final Participant player;
        int legal, maidens, wickets;
        long conceded, wides, noBalls;

        Bowler(Player player) {
            this.player = participant(player);
        }

        Bowling summary() {
            return new Bowling(player, legal, notation(legal), maidens, conceded, wickets, wides, noBalls,
                    rate(conceded, 6, legal));
        }
    }

    private static final class Stand {
        final Participant first, second;
        long firstRuns, secondRuns, extras;
        int legal;

        Stand(Participant first, Participant second) {
            this.first = first;
            this.second = second;
        }

        Partnership summary(int number, boolean unbroken) {
            return new Partnership(number, first, second, firstRuns, secondRuns, extras,
                    firstRuns + secondRuns + extras, legal, unbroken);
        }
    }

    private static final class OverFigures {
        final int number;
        final String status;
        final Bowler bowler;
        int deliveries, legal, wickets;
        long runs, extras, charged;
        Ball last;

        OverFigures(Over over, Bowler bowler) {
            this.number = over.getOverNumber();
            this.status = over.getStatus();
            this.bowler = bowler;
        }
    }
}
