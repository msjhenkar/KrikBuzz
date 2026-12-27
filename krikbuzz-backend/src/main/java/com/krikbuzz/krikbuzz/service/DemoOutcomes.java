package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scoring.InningsScore;
import com.krikbuzz.krikbuzz.entity.Player;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class DemoOutcomes {
    public record Outcome(int runs, int wides, int noBalls, boolean wicket) {}

    // Stable synthetic ratings, not historical player statistics.
    static int skill(Player player, boolean batting) {
        int base = switch (String.valueOf(player.getRole())) {
            case "BOWLER" -> batting ? 43 : 82;
            case "ALL_ROUNDER" -> 72;
            default -> batting ? 82 : 43;
        };
        return base + Math.floorMod((player.getName() + (batting ? ":bat" : ":bowl")).hashCode(), 17) - 8;
    }

    // T20 powerplay (1-6), middle (7-15) and death (16-20), scaled for short games.
    static double attack(InningsScore innings) {
        double progress = (double) innings.legalBalls() / innings.ballLimit();
        double intent = progress < .30 ? .35 : progress < .75 ? 0 : .85;
        if (innings.target() != null) {
            double required = 6.0 * (innings.target() - innings.runs())
                    / Math.max(1, innings.ballLimit() - innings.legalBalls());
            intent += Math.clamp((required - 8) / 6, -.75, 1.1);
        }
        if (innings.wickets() >= 6 && progress < .75) intent -= .25;
        return Math.clamp(intent, -.8, 1.5);
    }

    public Outcome next(InningsScore innings, Player batter, Player bowler) {
        return sample(innings, batter, bowler, ThreadLocalRandom.current().nextDouble());
    }

    static Outcome sample(InningsScore innings, Player batter, Player bowler, double roll) {
        double edge = (skill(batter, true) - skill(bowler, false)) / 100.0;
        double aggression = attack(innings) + (innings.freeHit() ? .6 : 0);
        if (roll < .03) return new Outcome(0, 1, 0, false);
        if (roll < .04) return new Outcome(0, 0, 1, false);
        double wicket = innings.freeHit() ? 0 : .042 + .018 * aggression - .035 * edge;
        if (roll < .04 + wicket) return new Outcome(0, 0, 0, true);
        double six = .047 + .025 * aggression + .04 * edge;
        double four = .116 + .035 * aggression + .08 * edge;
        int runs = roll >= 1 - six ? 6 : roll >= 1 - six - four ? 4
                : roll >= 1 - six - four - .13 ? 2 : roll < .34 - .10 * edge ? 0 : 1;
        return new Outcome(runs, 0, 0, false);
    }
}
