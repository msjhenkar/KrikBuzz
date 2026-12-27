package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.match.MatchResponse;
import com.krikbuzz.krikbuzz.entity.Match;
import com.krikbuzz.krikbuzz.entity.MatchRun;
import com.krikbuzz.krikbuzz.repository.MatchRepository;
import com.krikbuzz.krikbuzz.repository.MatchRunRepository;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MatchService {
    private static final Set<String> STATUSES = Set.of("scheduled", "live", "completed", "abandoned");
    private final MatchRepository matches;
    private final MatchRunRepository runs;

    public Page<MatchResponse> list(String status, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid page or size (1-100)");
        }
        if (status != null && !STATUSES.contains(status)) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid status");
        }
        return matches.listMatches(status, PageRequest.of(page, size));
    }

    public MatchResponse get(String publicId) {
        Match match = matches.findByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
        MatchRun run = runs.findFirstByMatch_IdOrderByRunNumberDesc(match.getId()).orElse(null);
        var winner = run == null ? null : run.getWinnerTeam();
        return new MatchResponse(match.getPublicId(),
                match.getHomeTeam().getId(), match.getAwayTeam().getId(), match.getStartsAt(),
                match.getFormat(), match.getOversPerInnings(), match.getStatus(),
                winner == null ? null : winner.getId(),
                match.getHomeTeam().getName(), match.getHomeTeam().getShortName(),
                match.getAwayTeam().getName(), match.getAwayTeam().getShortName(),
                run == null ? null : run.getTossWinnerId(), run == null ? null : run.getTossDecision());
    }
}
