package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.tournament.TournamentRequest;
import com.krikbuzz.krikbuzz.dto.tournament.TournamentResponse;
import com.krikbuzz.krikbuzz.entity.Tournament;
import com.krikbuzz.krikbuzz.repository.TournamentRepository;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TournamentService {
    private final TournamentRepository tournaments;

    public Page<TournamentResponse> list(String search, LocalDate activeOn, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid page or size (1-100)");
        }
        var pageable = PageRequest.of(page, size, Sort.by("startsOn", "id"));
        String name = search.strip();
        Page<Tournament> result = activeOn == null
                ? tournaments.findByNameContainingIgnoreCase(name, pageable)
                : tournaments.findByNameContainingIgnoreCaseAndStartsOnLessThanEqualAndEndsOnGreaterThanEqual(
                        name, activeOn, activeOn, pageable);
        return result.map(TournamentService::response);
    }

    public TournamentResponse get(Long id) {
        return response(requireTournament(id));
    }

    @Transactional
    public TournamentResponse create(TournamentRequest request) {
        return save(new Tournament(), request);
    }

    @Transactional
    public TournamentResponse update(Long id, TournamentRequest request) {
        return save(requireTournament(id), request);
    }

    private TournamentResponse save(Tournament tournament, TournamentRequest request) {
        tournament.setName(request.name());
        tournament.setStartsOn(request.startsOn());
        tournament.setEndsOn(request.endsOn());
        return response(tournaments.saveAndFlush(tournament));
    }

    @Transactional
    public void delete(Long id) {
        Tournament tournament = requireTournament(id);
        try {
            tournaments.delete(tournament);
            tournaments.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(CONFLICT, "Tournament is referenced by matches", ex);
        }
    }

    private Tournament requireTournament(Long id) {
        return tournaments.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Tournament not found"));
    }

    private static TournamentResponse response(Tournament tournament) {
        return new TournamentResponse(tournament.getId(), tournament.getName(),
                tournament.getStartsOn(), tournament.getEndsOn());
    }
}
