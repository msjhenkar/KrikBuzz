package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.match.MatchResponse;
import com.krikbuzz.krikbuzz.service.MatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class MatchController {
    private final MatchService matches;

    @GetMapping("/api/matches")
    public PagedModel<MatchResponse> list(@RequestParam(required = false) String status,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(matches.list(status, page, size));
    }

    @GetMapping("/api/matches/{publicId}")
    public MatchResponse get(@PathVariable String publicId) {
        return matches.get(publicId);
    }
}
