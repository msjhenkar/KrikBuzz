package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scoring.InningsScore;
import com.krikbuzz.krikbuzz.entity.Player;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class DemoOutcomesTest {
    private InningsScore state(int balls, Integer target, boolean freeHit) {
        return new InningsScore(1L, target == null ? 1 : 2, 1L, "live", target, 80, 3, balls,
                "", 1L, 2L, 3L, freeHit, 120);
    }

    @Test
    void phasesAndRequiredRateChangeAggression() {
        double middle = DemoOutcomes.attack(state(36, null, false));
        double powerplay = DemoOutcomes.attack(state(35, null, false));
        assertThat(powerplay).isGreaterThan(middle);
        assertThat(DemoOutcomes.attack(state(90, null, false))).isGreaterThan(powerplay);
        assertThat(DemoOutcomes.attack(state(60, 120, false))).isLessThan(middle);
        assertThat(DemoOutcomes.attack(state(60, 210, false))).isGreaterThan(middle);
    }

    @Test
    void skillsAffectOutcomesAndFreeHitsProtectTheBatter() {
        var batter = new Player();
        batter.setName("Alex");
        batter.setRole("BATTER");
        var bowler = new Player();
        bowler.setName("Sam");
        bowler.setRole("BOWLER");
        assertThat(DemoOutcomes.skill(batter, true)).isGreaterThan(DemoOutcomes.skill(bowler, true));
        assertThat(DemoOutcomes.skill(bowler, false)).isGreaterThan(DemoOutcomes.skill(batter, false));
        assertThat(DemoOutcomes.sample(state(40, null, false), batter, bowler, .05).wicket()).isTrue();
        assertThat(DemoOutcomes.sample(state(40, null, true), batter, bowler, .05).wicket()).isFalse();
        assertThat(DemoOutcomes.sample(state(40, null, false), batter, bowler, .34).runs())
                .isGreaterThanOrEqualTo(DemoOutcomes.sample(state(40, null, false), bowler, bowler, .34).runs());
    }
}
