package com.krikbuzz.krikbuzz.dto.scoring;

import jakarta.validation.constraints.*;

public record BallRequest(
        @NotNull @PositiveOrZero Long expectedSeq,
        @NotNull @Positive Long bowlerId,
        @Min(0) @Max(99) Integer batRuns,
        @Min(0) @Max(99) Integer wides,
        @Min(0) @Max(1) Integer noBalls,
        @Min(0) @Max(99) Integer byes,
        @Min(0) @Max(99) Integer legByes,
        @Min(0) @Max(99) Integer penaltyRuns,
        @Positive Long dismissedPlayerId,
        @Pattern(regexp = "BOWLED|CAUGHT|LBW|STUMPED|HIT_WICKET|RUN_OUT") String wicketType,
        @Positive Long nextBatterId
) {
    public BallRequest {
        batRuns = batRuns == null ? 0 : batRuns;
        wides = wides == null ? 0 : wides;
        noBalls = noBalls == null ? 0 : noBalls;
        byes = byes == null ? 0 : byes;
        legByes = legByes == null ? 0 : legByes;
        penaltyRuns = penaltyRuns == null ? 0 : penaltyRuns;
    }

    @AssertTrue(message = "Incompatible runs or extras")
    public boolean isScoringValid() {
        if (wides > 0) {
            return noBalls == 0 && batRuns == 0 && byes == 0 && legByes == 0;
        }
        return (batRuns == 0 || (byes == 0 && legByes == 0)) && (byes == 0 || legByes == 0);
    }

    @AssertTrue(message = "Supply both dismissal fields, and a replacement only on a wicket")
    public boolean isDismissalValid() {
        return dismissedPlayerId == null ? wicketType == null && nextBatterId == null : wicketType != null;
    }

    // Mandatory wide/no-ball awards and penalties do not change ends.
    public int runningRuns() {
        return batRuns + byes + legByes + Math.max(0, wides - 1);
    }
}
