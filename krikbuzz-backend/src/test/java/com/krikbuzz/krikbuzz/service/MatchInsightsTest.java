package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scorecard.MatchScorecard;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class MatchInsightsTest {
    @Test
    void onlyUnrecognizedSignedInQuestionsReachTheModel() {
        var cards = mock(ScorecardService.class);
        var model = mock(ChatModerator.class);
        var insights = new MatchInsights(cards, model);
        var jwt = mock(Jwt.class);
        var innings = mock(MatchScorecard.InningsCard.class);
        when(innings.wickets()).thenReturn(3L);
        when(cards.match("demo")).thenReturn(new MatchScorecard("demo", "live", 1L, null, List.of(innings)));
        var question = new MatchInsights.Question("How many are still to fall?");
        assertThat(insights.ask("demo", question, null)).containsEntry("answer", MatchInsights.UNKNOWN);
        assertThat(insights.ask("demo", new MatchInsights.Question("How many wickets are left?"), jwt))
                .containsEntry("answer", "7 wickets remaining.");
        verifyNoInteractions(model);

        when(model.questionIntent(anyString(), eq("how many are still to fall"))).thenReturn("LEFT");
        assertThat(insights.ask("demo", question, jwt)).containsEntry("answer", "7 wickets remaining.");
    }
}
