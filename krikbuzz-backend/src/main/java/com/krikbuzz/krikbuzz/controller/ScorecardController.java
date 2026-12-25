package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.scorecard.MatchScorecard;
import com.krikbuzz.krikbuzz.service.ScorecardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/matches/{publicId}")
public class ScorecardController {
    private final ScorecardService scorecards;

    @GetMapping("/scorecard")
    public MatchScorecard match(@PathVariable String publicId) {
        return scorecards.match(publicId);
    }

    @GetMapping("/innings/{inningsId}/scorecard")
    public MatchScorecard.InningsCard innings(@PathVariable String publicId, @PathVariable Long inningsId) {
        return scorecards.innings(publicId, inningsId);
    }
}
