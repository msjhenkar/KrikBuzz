package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.scoring.*;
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

    @GetMapping("/api/matches/{publicId}/score")
    public LiveScore score(@PathVariable String publicId) {
        return scoring.score(publicId);
    }

    @GetMapping("/api/matches/{publicId}/balls")
    public List<DeliveryResponse> history(@PathVariable String publicId,
                                          @RequestParam(defaultValue = "0") long after,
                                          @RequestParam(defaultValue = "50") int limit) {
        return scoring.history(publicId, after, limit);
    }

    @PostMapping("/api/admin/matches/{publicId}/innings/{inningsId}/undo")
    public LiveScore undo(@PathVariable String publicId, @PathVariable Long inningsId,
                          @RequestParam long expectedSeq) {
        return scoring.undo(publicId, inningsId, expectedSeq);
    }

    @PostMapping("/api/admin/matches/{publicId}/super-overs")
    @ResponseStatus(HttpStatus.CREATED)
    public LiveScore superOver(@PathVariable String publicId, @RequestParam long expectedSeq,
                               @Valid @RequestBody StartInningsRequest request) {
        return scoring.superOver(publicId, expectedSeq, request);
    }

    @PatchMapping("/api/admin/matches/{publicId}/chase")
    public LiveScore revise(@PathVariable String publicId, @Valid @RequestBody ChaseRevision request) {
        return scoring.revise(publicId, request);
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
