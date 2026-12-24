package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.player.PlayerRequest;
import com.krikbuzz.krikbuzz.dto.player.PlayerResponse;
import com.krikbuzz.krikbuzz.entity.Player;
import com.krikbuzz.krikbuzz.repository.PlayerRepository;
import com.krikbuzz.krikbuzz.repository.TeamRepository;
import java.util.List;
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
public class PlayerService {
    private final PlayerRepository players;
    private final TeamRepository teams;

    public Page<PlayerResponse> list(String search, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid page or size (1-100)");
        }
        var pageable = PageRequest.of(page, size, Sort.by("name", "id"));
        return (search.isBlank() ? players.findAll(pageable)
                : players.findByNameContainingIgnoreCase(search.strip(), pageable))
                .map(PlayerService::response);
    }

    public PlayerResponse get(Long id) {
        return response(requirePlayer(id));
    }

    @Transactional
    public PlayerResponse create(PlayerRequest request) {
        return save(new Player(), request);
    }

    @Transactional
    public PlayerResponse update(Long id, PlayerRequest request) {
        return save(requirePlayer(id), request);
    }

    private PlayerResponse save(Player player, PlayerRequest request) {
        player.setName(request.name());
        player.setRole(request.role());
        return response(players.saveAndFlush(player));
    }

    @Transactional
    public void delete(Long id) {
        Player player = requirePlayer(id);
        try {
            players.delete(player);
            players.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(CONFLICT, "Player is referenced by a team or match", ex);
        }
    }

    public List<PlayerResponse> roster(Long teamId) {
        requireTeam(teamId);
        return players.findByTeamId(teamId).stream().map(PlayerService::response).toList();
    }

    @Transactional
    public void addToTeam(Long teamId, Long playerId) {
        requireTeam(teamId);
        requirePlayer(playerId);
        try {
            players.addToTeam(teamId, playerId);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(CONFLICT, "Team or player no longer exists", ex);
        }
    }

    @Transactional
    public void removeFromTeam(Long teamId, Long playerId) {
        if (players.removeFromTeam(teamId, playerId) == 0) {
            throw new ResponseStatusException(NOT_FOUND, "Player is not on this team");
        }
    }

    private void requireTeam(Long id) {
        if (!teams.existsById(id)) {
            throw new ResponseStatusException(NOT_FOUND, "Team not found");
        }
    }

    private Player requirePlayer(Long id) {
        return players.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Player not found"));
    }

    private static PlayerResponse response(Player player) {
        return new PlayerResponse(player.getId(), player.getName(), player.getRole(), player.getCreatedAt());
    }
}
