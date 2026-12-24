package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.player.PlayerRequest;
import com.krikbuzz.krikbuzz.dto.player.PlayerResponse;
import com.krikbuzz.krikbuzz.service.PlayerService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class PlayerController {
    private final PlayerService players;

    @GetMapping("/api/players")
    public PagedModel<PlayerResponse> list(@RequestParam(defaultValue = "") String search,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(players.list(search, page, size));
    }

    @GetMapping("/api/players/{id}")
    public PlayerResponse get(@PathVariable Long id) {
        return players.get(id);
    }

    @PostMapping("/api/admin/players")
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerResponse create(@Valid @RequestBody PlayerRequest request) {
        return players.create(request);
    }

    @PutMapping("/api/admin/players/{id}")
    public PlayerResponse update(@PathVariable Long id, @Valid @RequestBody PlayerRequest request) {
        return players.update(id, request);
    }

    @DeleteMapping("/api/admin/players/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        players.delete(id);
    }

    @GetMapping("/api/teams/{teamId}/players")
    public List<PlayerResponse> roster(@PathVariable Long teamId) {
        return players.roster(teamId);
    }

    @PutMapping("/api/admin/teams/{teamId}/players/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addToTeam(@PathVariable Long teamId, @PathVariable Long playerId) {
        players.addToTeam(teamId, playerId);
    }

    @DeleteMapping("/api/admin/teams/{teamId}/players/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFromTeam(@PathVariable Long teamId, @PathVariable Long playerId) {
        players.removeFromTeam(teamId, playerId);
    }
}
