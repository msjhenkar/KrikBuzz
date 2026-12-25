package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scorecard.MatchScorecard;
import com.krikbuzz.krikbuzz.dto.scorecard.MatchScorecard.InningsCard;
import com.krikbuzz.krikbuzz.entity.Innings;
import com.krikbuzz.krikbuzz.entity.MatchRun;
import com.krikbuzz.krikbuzz.entity.Scorecard;
import com.krikbuzz.krikbuzz.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ScorecardService {
    private final MatchRepository matches;
    private final MatchRunRepository runs;
    private final InningsRepository innings;
    private final ScorecardRepository scores;
    private final BallRepository balls;
    private final PlayerRepository players;

    public MatchScorecard match(String publicId) {
        MatchRun run = currentRun(publicId);
        var totals = scores.findByMatchRunId(run.getId()).stream()
                .collect(Collectors.toMap(Scorecard::getInningsId, Function.identity()));
        List<InningsCard> cards = innings.findByMatchRunIdOrderByInningsNumber(run.getId()).stream()
                .map(i -> card(i, totals.get(i.getId()))).toList();
        return new MatchScorecard(publicId, run.getStatus(), run.getMatch().getLastSeq(),
                run.getWinnerTeam() == null ? null : run.getWinnerTeam().getId(), cards);
    }

    public InningsCard innings(String publicId, Long inningsId) {
        if (inningsId <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "Innings ID must be positive");
        }
        MatchRun run = currentRun(publicId);
        Innings current = innings.findById(inningsId)
                .filter(i -> i.getMatchRun().getId().equals(run.getId()))
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Innings not found for this match"));
        return card(current, scores.findById(inningsId).orElseThrow());
    }

    private MatchRun currentRun(String publicId) {
        if (publicId.isBlank() || publicId.length() > 50) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid match public ID");
        }
        var match = matches.findByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
        return runs.findFirstByMatch_IdOrderByRunNumberDesc(match.getId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match run not found"));
    }

    private InningsCard card(Innings current, Scorecard total) {
        var stats = new InningsStatistics();
        balls.findByOver_Innings_IdOrderBySeqAsc(current.getId()).forEach(stats::record);
        return stats.finish(current, total,
                players.findSquad(current.getMatchRun().getId(), total.getBattingTeamId()));
    }
}
