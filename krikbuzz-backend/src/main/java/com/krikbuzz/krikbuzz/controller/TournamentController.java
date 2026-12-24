package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.tournament.*;
import com.krikbuzz.krikbuzz.service.TournamentService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class TournamentController {
    private final TournamentService tournaments;

    @GetMapping("/api/tournaments")
    public PagedModel<TournamentResponse> list(@RequestParam(defaultValue = "") String search,
                                         @RequestParam(required = false)
                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate activeOn,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(tournaments.list(search, activeOn, page, size));
    }

    @GetMapping("/api/tournaments/{id}")
    public TournamentResponse get(@PathVariable Long id) {
        return tournaments.get(id);
    }

    @PostMapping("/api/admin/tournaments")
    @ResponseStatus(HttpStatus.CREATED)
    public TournamentResponse create(@Valid @RequestBody TournamentRequest request) {
        return tournaments.create(request);
    }

    @PutMapping("/api/admin/tournaments/{id}")
    public TournamentResponse update(@PathVariable Long id, @Valid @RequestBody TournamentRequest request) {
        return tournaments.update(id, request);
    }

    @DeleteMapping("/api/admin/tournaments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        tournaments.delete(id);
    }
}
