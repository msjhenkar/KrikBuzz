package com.krikbuzz.krikbuzz.realtime;

/** Signals that the match score or status changed within a write transaction. */
public record ScoreChanged(String publicId) {
    public ScoreChanged {
        if (publicId == null || publicId.isBlank()) {
            throw new IllegalArgumentException("Match public ID is required");
        }
    }
}
