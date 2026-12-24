package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import lombok.Getter;

@Getter
@Entity
@Table(name = "scorecards")
@Immutable
public class Scorecard {
    @Id
    private Long inningsId;

    private Long matchId;

    private int inningsNumber;

    private Long battingTeamId;

    private long runs;

    private long wickets;

    private long legalBalls;
}
