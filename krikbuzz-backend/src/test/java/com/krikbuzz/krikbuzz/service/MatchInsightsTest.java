package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scorecard.MatchScorecard;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class MatchInsightsTest {
    @Test
    void battingQuestionsFollowTheLivePairLocally() {
        var cards = mock(ScorecardService.class);
        var model = mock(ChatModerator.class);
        var insights = new MatchInsights(cards, model);
        var innings = mock(MatchScorecard.InningsCard.class);
        when(cards.match("demo")).thenReturn(new MatchScorecard("demo", "live", 1L, null, List.of(innings)));
        when(innings.status()).thenReturn("live");
        var pair = new MatchInsights.Question("Who is currently batting?");
        var strike = new MatchInsights.Question("who is on strike");
        var partner = new MatchInsights.Question("Who is the non striker?");
        assertThat(insights.ask("demo", pair, null).get("answer")).contains("hasn't been recorded");
        var first = new MatchScorecard.Participant(1L, "Rohit");
        var second = new MatchScorecard.Participant(2L, "Virat");
        when(innings.striker()).thenReturn(first);
        when(innings.nonStriker()).thenReturn(second);
        assertThat(insights.ask("demo", pair, null)).containsEntry("answer", "Rohit is on strike and Virat is the non-striker.");
        assertThat(insights.ask("demo", strike, null)).containsEntry("answer", "Rohit is on strike.");
        assertThat(insights.ask("demo", partner, null)).containsEntry("answer", "Virat is the non-striker.");
        when(innings.striker()).thenReturn(second);
        when(innings.nonStriker()).thenReturn(first);
        assertThat(insights.ask("demo", strike, null)).containsEntry("answer", "Virat is on strike.");
        assertThat(insights.ask("demo", new MatchInsights.Question("Who's the non-striker?"), null))
                .containsEntry("answer", "Rohit is the non-striker.");
        when(innings.status()).thenReturn("completed");
        assertThat(insights.ask("demo", pair, null).get("answer")).contains("No innings");
        verifyNoInteractions(model);
    }

    @Test
    void currentBowlerUsesLiveOverWithoutCallingModel() {
        var cards = mock(ScorecardService.class);
        var model = mock(ChatModerator.class);
        var insights = new MatchInsights(cards, model);
        var innings = mock(MatchScorecard.InningsCard.class);
        when(cards.match("demo")).thenReturn(new MatchScorecard("demo", "live", 1L, null, List.of(innings)));
        when(innings.status()).thenReturn("live");
        var over = mock(MatchScorecard.OverSummary.class);
        when(over.bowler()).thenReturn(new MatchScorecard.Participant(1L, "Bumrah"));
        when(over.overNumber()).thenReturn(3);
        when(innings.overSummaries()).thenReturn(List.of(over));
        for (String text : List.of("who is the current bowler", "Who's bowling right now?", "Who is bowling?")) {
            assertThat(insights.ask("demo", new MatchInsights.Question(text), null))
                    .containsEntry("answer", "Bumrah is bowling over 3.");
        }
        when(over.legalBalls()).thenReturn(6);
        var question = new MatchInsights.Question("Who is the current bowler?");
        assertThat(insights.ask("demo", question, null).get("answer")).contains("bowled the last over");
        when(innings.status()).thenReturn("completed");
        assertThat(insights.ask("demo", question, null).get("answer")).contains("No innings");
        verifyNoInteractions(model);
    }

    @Test
    void signedInQuestionsTryProviderFirstAndFallBackLocally() {
        var cards = mock(ScorecardService.class);
        var model = mock(ChatModerator.class);
        var insights = new MatchInsights(cards, model);
        var jwt = mock(Jwt.class);
        var innings = mock(MatchScorecard.InningsCard.class);
        when(innings.wickets()).thenReturn(3L);
        when(cards.match("demo")).thenReturn(new MatchScorecard("demo", "live", 1L, null, List.of(innings)));
        var question = new MatchInsights.Question("How many are still to fall?");
        assertThat(insights.ask("demo", question, null)).containsEntry("answer", MatchInsights.UNKNOWN);
        verifyNoInteractions(model);
        var known = new MatchInsights.Question("How many wickets are left?");
        when(model.questionIntent(anyString(), eq("how many wickets are left")))
                .thenReturn(new ChatModerator.Reply("", "LOCAL_QUOTA"),
                        new ChatModerator.Reply("UNKNOWN", "GROQ"), new ChatModerator.Reply("invalid response", "GROQ"));
        for (int n = 0; n < 3; n++) {
            assertThat(insights.ask("demo", known, jwt)).containsEntry("source", n == 0 ? "LOCAL_QUOTA" : "LOCAL").containsEntry("answer", "7 wickets remaining.");
        }
        verify(model, times(3)).questionIntent(anyString(), eq("how many wickets are left"));

        when(model.questionIntent(anyString(), eq("how many are still to fall"))).thenReturn(new ChatModerator.Reply("LEFT", "GROQ"));
        assertThat(insights.ask("demo", question, jwt)).containsEntry("source", "GROQ").containsEntry("answer", "7 wickets remaining.");
    }
}
