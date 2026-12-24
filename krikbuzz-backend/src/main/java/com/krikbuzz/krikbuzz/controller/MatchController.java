package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.match.MatchRequest;
import com.krikbuzz.krikbuzz.dto.match.MatchResponse;
import com.krikbuzz.krikbuzz.dto.match.MatchStatusRequest;
import com.krikbuzz.krikbuzz.service.MatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class MatchController {
    private final MatchService matches;

    @GetMapping("/api/matches")
    public PagedModel<MatchResponse> list(@RequestParam(required = false) Long tournamentId,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(matches.list(tournamentId, status, page, size));
    }

    @GetMapping("/api/matches/{publicId}")
    public MatchResponse get(@PathVariable String publicId) {
        return matches.get(publicId);
    }

    @PostMapping("/api/admin/matches")
    @ResponseStatus(HttpStatus.CREATED)
    public MatchResponse schedule(@Valid @RequestBody MatchRequest request) {
        return matches.schedule(request);
    }

    @PutMapping("/api/admin/matches/{publicId}")
    public MatchResponse reschedule(@PathVariable String publicId, @Valid @RequestBody MatchRequest request) {
        return matches.reschedule(publicId, request);
    }

    @PatchMapping("/api/admin/matches/{publicId}/status")
    public MatchResponse transition(@PathVariable String publicId, @Valid @RequestBody MatchStatusRequest request) {
        return matches.transition(publicId, request);
    }
}
