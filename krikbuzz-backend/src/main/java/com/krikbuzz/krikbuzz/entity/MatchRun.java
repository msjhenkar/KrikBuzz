package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "match_runs")
public class MatchRun extends IdentityEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    private Match match;

    private long runNumber;
    private Long homeTeamId;
    private Long awayTeamId;
    private Long tossWinnerId;
    private String tossDecision;

    private String status = "scheduled";

    @ManyToOne(fetch = FetchType.LAZY)
    private Team winnerTeam;

    private Instant startedAt;

    private Instant endedAt;
}
