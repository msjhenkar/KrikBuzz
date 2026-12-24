package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.UpdateTimestamp;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "match_leaderboard")
public class LeaderboardEntry {
    @EmbeddedId
    private LeaderboardId id;

    @MapsId("matchRunId")
    @ManyToOne(fetch = FetchType.LAZY)
    private MatchRun matchRun;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY)
    private User user;

    private int totalPoints;

    private int totalPredictions;

    private int correctPredictions;

    @UpdateTimestamp
    @Setter(AccessLevel.NONE)
    private Instant updatedAt;
}
