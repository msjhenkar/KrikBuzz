package com.krikbuzz.krikbuzz.dto.scoring;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

public record ChaseRevision(@NotNull @PositiveOrZero Long expectedSeq, @Positive int ballLimit,
                            @Positive Integer target,
                            @Positive @Max(100) BigDecimal firstResources,
                            @Positive @Max(100) BigDecimal chaseResources,
                            @Positive @Max(1000) Integer g50) {
    public int targetFor(long firstRuns) {
        if (target != null && firstResources == null && chaseResources == null && g50 == null) return target;
        if (target != null || firstResources == null || chaseResources == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Submit the official target or both resource percentages");
        }
        BigDecimal score = BigDecimal.valueOf(firstRuns);
        BigDecimal extra = chaseResources.subtract(firstResources);
        if (extra.signum() <= 0) {
            return score.multiply(chaseResources).divide(firstResources, 0, RoundingMode.DOWN).intValueExact() + 1;
        }
        if (g50 == null) throw new ResponseStatusException(BAD_REQUEST, "Supply G50 for increased resources");
        return score.add(extra.multiply(BigDecimal.valueOf(g50)).movePointLeft(2)).intValue() + 1;
    }
}
