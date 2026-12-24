package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record LeaderboardId(Long matchRunId, Long userId) implements Serializable {}
