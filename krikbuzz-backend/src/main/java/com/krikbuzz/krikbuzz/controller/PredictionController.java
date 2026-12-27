package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.service.PredictionService;
import com.krikbuzz.krikbuzz.service.PredictionService.*;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/matches/{publicId}")
public class PredictionController {
    private final PredictionService predictions;

    @PostMapping("/predictions")
    @ResponseStatus(HttpStatus.CREATED)
    public Receipt predict(@PathVariable String publicId, @AuthenticationPrincipal Jwt jwt,
                           @Valid @RequestBody Pick pick) {
        return predictions.submit(publicId, Long.parseLong(jwt.getSubject()), pick);
    }

    @GetMapping("/predictions/me")
    public org.springframework.http.ResponseEntity<Receipt> mine(
            @PathVariable String publicId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam long runId, @RequestParam int innings, @RequestParam int over) {
        var pick = predictions.findPick(publicId, Long.parseLong(jwt.getSubject()), runId, innings, over);
        return pick.map(org.springframework.http.ResponseEntity::ok)
                .orElseGet(() -> org.springframework.http.ResponseEntity.noContent().build());
    }

    @GetMapping("/leaderboard")
    public List<Standing> leaderboard(@PathVariable String publicId, @RequestParam(required = false) Long runId) {
        return runId == null ? predictions.board(publicId).leaderboard() : predictions.history(publicId, runId);
    }
}
