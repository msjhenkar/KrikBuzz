package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.team.*;
import com.krikbuzz.krikbuzz.service.TeamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class TeamController {
    private final TeamService teams;

    @GetMapping("/api/teams")
    public PagedModel<TeamResponse> list(@RequestParam(defaultValue = "") String search,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(teams.list(search, page, size));
    }

    @GetMapping("/api/teams/{id}")
    public TeamResponse get(@PathVariable Long id) {
        return teams.get(id);
    }

    @PostMapping("/api/admin/teams")
    @ResponseStatus(HttpStatus.CREATED)
    public TeamResponse create(@Valid @RequestBody CreateTeamRequest request) {
        return teams.create(request);
    }

    @PutMapping("/api/admin/teams/{id}")
    public TeamResponse update(@PathVariable Long id, @Valid @RequestBody UpdateTeamRequest request) {
        return teams.update(id, request);
    }

    @PutMapping("/api/admin/teams/{id}/manager")
    public TeamResponse assignManager(@PathVariable Long id, @Valid @RequestBody AssignedManagerRequest request) {
        return teams.assignManager(id, request);
    }

    @DeleteMapping("/api/admin/teams/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        teams.delete(id);
    }
}
