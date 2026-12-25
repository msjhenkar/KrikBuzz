package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.match.MatchRequest;
import com.krikbuzz.krikbuzz.dto.match.MatchResponse;
import com.krikbuzz.krikbuzz.dto.match.MatchStatusRequest;
import com.krikbuzz.krikbuzz.entity.Match;
import com.krikbuzz.krikbuzz.entity.MatchRun;
import com.krikbuzz.krikbuzz.entity.Team;
import com.krikbuzz.krikbuzz.entity.Tournament;
import com.krikbuzz.krikbuzz.repository.MatchRepository;
import com.krikbuzz.krikbuzz.repository.InningsRepository;
import com.krikbuzz.krikbuzz.repository.MatchRunRepository;
import com.krikbuzz.krikbuzz.repository.TeamRepository;
import com.krikbuzz.krikbuzz.repository.TournamentRepository;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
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
    private final com.krikbuzz.krikbuzz.realtime.ScoreEventPublisher events;
    private final MatchRepository matches;
    private final InningsRepository innings;
    private final MatchRunRepository runs;
    private final TeamRepository teams;
    private final TournamentRepository tournaments;

    public Page<MatchResponse> list(Long tournamentId, String status, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid page or size (1-100)");
        }
        if ((status != null && !STATUSES.contains(status)) || (tournamentId != null && tournamentId <= 0)) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid status or tournament ID");
        }
        return matches.listMatches(tournamentId, status, PageRequest.of(page, size));
    }

    public MatchResponse get(String publicId) {
        Match match = matches.findByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
        Team winner = runs.findFirstByMatch_IdOrderByRunNumberDesc(match.getId())
                .map(MatchRun::getWinnerTeam).orElse(null);
        return response(match, winner);
    }

    @Transactional
    public MatchResponse schedule(MatchRequest request) {
        Match match = new Match();
        match.setPublicId(UUID.randomUUID().toString());
        applySchedule(match, request);
        matches.saveAndFlush(match);
        MatchRun run = new MatchRun();
        run.setMatch(match);
        run.setRunNumber(1);
        runs.save(run);
        return response(match, null);
    }

    @Transactional
    public MatchResponse reschedule(String publicId, MatchRequest request) {
        Match match = lockMatch(publicId);
        if (!"scheduled".equals(match.getStatus())) {
            throw new ResponseStatusException(CONFLICT, "Only scheduled matches can be edited");
        }
        applySchedule(match, request);
        return response(match, null);
    }

    private void applySchedule(Match match, MatchRequest request) {
        Instant start = request.startsAt().truncatedTo(ChronoUnit.MICROS);
        Tournament tournament = null;
        if (request.tournamentId() != null) {
            tournament = tournaments.lockById(request.tournamentId())
                    .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Tournament not found"));
            var date = start.atZone(ZoneOffset.UTC).toLocalDate();
            if ((tournament.getStartsOn() != null && date.isBefore(tournament.getStartsOn()))
                    || (tournament.getEndsOn() != null && date.isAfter(tournament.getEndsOn()))) {
                throw new ResponseStatusException(BAD_REQUEST, "Match must start within tournament dates (UTC)");
            }
        }

        // Lock in ID order before checking availability, even when home and away are reversed.
        var ids = List.of(request.homeTeamId(), request.awayTeamId());
        var selected = teams.lockForScheduling(ids);
        if (selected.size() != 2) {
            throw new ResponseStatusException(NOT_FOUND, "Team not found");
        }
        if (matches.hasScheduleConflict(match.getPublicId(), start, ids)) {
            throw new ResponseStatusException(CONFLICT, "A team already has a match at this time");
        }
        int home = selected.get(0).getId().equals(request.homeTeamId()) ? 0 : 1;
        match.setHomeTeam(selected.get(home));
        match.setAwayTeam(selected.get(1 - home));
        match.setTournament(tournament);
        match.setStartsAt(start);
        match.setVenue(request.venue());
        match.setFormat(request.format());
        match.setOversPerInnings(request.oversPerInnings());
    }

    @Transactional
    public MatchResponse transition(String publicId, MatchStatusRequest request) {
        Match match = lockMatch(publicId);
        String next = request.status();
        boolean allowed = switch (match.getStatus()) {
            case "scheduled" -> "live".equals(next) || "abandoned".equals(next);
            case "live" -> "completed".equals(next) || "abandoned".equals(next);
            default -> false;
        };
        if (!allowed) {
            throw new ResponseStatusException(CONFLICT, "Cannot change " + match.getStatus() + " to " + next);
        }
        MatchRun run = runs.findFirstByMatch_IdOrderByRunNumberDesc(match.getId())
                .filter(r -> match.getStatus().equals(r.getStatus()))
                .orElseThrow(() -> new ResponseStatusException(CONFLICT, "No matching current run"));
        var ids = List.of(match.getHomeTeam().getId(), match.getAwayTeam().getId());
        Long winnerId = request.winnerTeamId();
        if (winnerId != null && (!"completed".equals(next) || !ids.contains(winnerId))) {
            throw new ResponseStatusException(BAD_REQUEST, "Only a participating team can win a completed match");
        }
        if ("live".equals(next)) {
            teams.lockForScheduling(ids);
            if (matches.hasLiveMatch(ids)) {
                throw new ResponseStatusException(CONFLICT, "A team is already playing a live match");
            }
            run.setStartedAt(Instant.now());
        } else {
            if ("completed".equals(next) && innings.existsByMatchRunIdAndStrikerIsNotNull(run.getId())) {
                throw new ResponseStatusException(CONFLICT, "The scoring engine determines the match result");
            }
            run.setEndedAt(Instant.now());
            if ("abandoned".equals(next)) {
                innings.findByMatchRunIdOrderByInningsNumber(run.getId()).stream()
                        .filter(i -> "live".equals(i.getStatus()))
                        .forEach(i -> {
                            i.setStatus("completed");
                            i.setEndedAt(run.getEndedAt());
                        });
            }
        }
        if (winnerId != null) {
            run.setWinnerTeam(winnerId.equals(ids.get(0)) ? match.getHomeTeam() : match.getAwayTeam());
        }
        match.setStatus(next);
        run.setStatus(next);
        events.scoreChanged(publicId);
        return response(match, run.getWinnerTeam());
    }

    private Match lockMatch(String publicId) {
        return matches.lockByPublicId(publicId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
    }

    private static MatchResponse response(Match match, Team winner) {
        return new MatchResponse(match.getPublicId(),
                match.getTournament() == null ? null : match.getTournament().getId(),
                match.getHomeTeam().getId(), match.getAwayTeam().getId(), match.getStartsAt(),
                match.getVenue(), match.getFormat(), match.getOversPerInnings(), match.getStatus(),
                winner == null ? null : winner.getId());
    }
}
