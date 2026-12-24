package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.team.*;
import com.krikbuzz.krikbuzz.entity.Team;
import com.krikbuzz.krikbuzz.repository.TeamRepository;
import com.krikbuzz.krikbuzz.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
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
public class TeamService {
    private final TeamRepository teams;
    private final UserRepository users;

    public Page<TeamResponse> list(String search, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid page or size (1-100)");
        }
        var pageable = PageRequest.of(page, size, Sort.by("name", "id"));
        String query = search == null ? "" : search.strip();
        return (query.isEmpty() ? teams.findAll(pageable)
                : teams.findByNameContainingIgnoreCaseOrShortNameContainingIgnoreCase(query, query, pageable))
                .map(TeamService::response);
    }

    public TeamResponse get(Long id) {
        return response(requireTeam(id));
    }

    @Transactional
    public TeamResponse create(CreateTeamRequest request) {
        return save(new Team(), request.name(), request.shortName(), request.logoUrl());
    }

    @Transactional
    public TeamResponse update(Long id, UpdateTeamRequest request) {
        return save(requireTeam(id), request.name(), request.shortName(), request.logoUrl());
    }

    private TeamResponse save(Team team, String name, String shortName, String logoUrl) {
        boolean duplicate = team.getId() == null
                ? teams.existsByShortNameIgnoreCase(shortName)
                : teams.existsByShortNameIgnoreCaseAndIdNot(shortName, team.getId());
        if (duplicate) {
            throw duplicateShortName();
        }
        team.setName(name);
        team.setShortName(shortName);
        team.setLogoUrl(logoUrl);
        try {
            return response(teams.saveAndFlush(team));
        } catch (DataIntegrityViolationException ex) {
            // A concurrent write may have won after the duplicate check.
            if (ex.getCause() instanceof ConstraintViolationException violation
                    && "ux_teams_short_name_upper".equals(violation.getConstraintName())) {
                throw duplicateShortName();
            }
            throw ex;
        }
    }

    @Transactional
    public TeamResponse assignManager(Long id, AssignedManagerRequest request) {
        Team team = requireTeam(id);
        team.setManager(users.findById(request.managerId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Manager not found")));
        return response(team);
    }

    @Transactional
    public void delete(Long id) {
        requireTeam(id);
        if (teams.existsByIdAndPlayersIsNotEmpty(id)) {
            throw new ResponseStatusException(CONFLICT, "Remove players before deleting the team");
        }
        try {
            // Delete only the team row so foreign keys also protect concurrent roster changes.
            teams.deleteAllByIdInBatch(java.util.List.of(id));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(CONFLICT, "Team is still referenced by other records", ex);
        }
    }

    private Team requireTeam(Long id) {
        return teams.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Team not found"));
    }

    private static ResponseStatusException duplicateShortName() {
        return new ResponseStatusException(CONFLICT, "Team short name already exists");
    }

    private static TeamResponse response(Team team) {
        return new TeamResponse(team.getId(), team.getName(), team.getShortName(), team.getLogoUrl(),
                team.getManager() == null ? null : team.getManager().getId(), team.getCreatedAt());
    }
}
