package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.scoring.*;
import com.krikbuzz.krikbuzz.service.DemoSimulator;
import com.krikbuzz.krikbuzz.service.ScoringService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ScoringController {
    private final ScoringService scoring;
    private final DemoSimulator simulator;

    @PostMapping("/api/matches/{publicId}/simulate")
    public LiveScore simulate(@PathVariable String publicId) {
        return simulator.advance(publicId);
    }

    @GetMapping("/api/matches/{publicId}/score")
    public LiveScore score(@PathVariable String publicId) {
        return scoring.score(publicId);
    }

    @GetMapping("/api/matches/{publicId}/deliveries")
    public ScoringService.RunDeliveries deliveries(@PathVariable String publicId,
            @RequestParam(required = false) Long beforeRun) {
        return scoring.deliveries(publicId, beforeRun);
    }

    public record BallHistory(List<DeliveryResponse> balls) {}

    @GetMapping(value = "/api/matches/{publicId}/balls", params = "since")
    public BallHistory replay(@PathVariable String publicId, @RequestParam long since) {
        return new BallHistory(scoring.replay(publicId, since));
    }

    @GetMapping(value = "/api/matches/{publicId}/balls", params = "!since")
    public List<DeliveryResponse> history(@PathVariable String publicId,
                                          @RequestParam(defaultValue = "0") long after,
                                          @RequestParam(defaultValue = "50") int limit) {
        return scoring.history(publicId, after, limit);
    }

    @PostMapping("/api/admin/matches/{publicId}/innings")
    @ResponseStatus(HttpStatus.CREATED)
    public LiveScore start(@PathVariable String publicId, @Valid @RequestBody StartInningsRequest request) {
        return scoring.start(publicId, request);
    }

    @PostMapping("/api/admin/matches/{publicId}/innings/{inningsId}/balls")
    @ResponseStatus(HttpStatus.CREATED)
    public LiveScore deliver(@PathVariable String publicId, @PathVariable Long inningsId,
                             @Valid @RequestBody BallRequest request) {
        return scoring.deliver(publicId, inningsId, request);
    }
}
