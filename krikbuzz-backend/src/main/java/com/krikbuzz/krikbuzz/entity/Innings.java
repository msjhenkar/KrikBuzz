package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "innings")
public class Innings extends IdentityEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY)
    private MatchRun matchRun;

    private int inningsNumber;

    private String battingSide;

    private Integer target;
    private Integer ballLimit;
    private boolean revised;

    @ManyToOne(fetch = FetchType.LAZY)
    private Player striker;

    @ManyToOne(fetch = FetchType.LAZY)
    private Player nonStriker;

    private boolean freeHit;

    private String status = "upcoming";

    private Instant startedAt;

    private Instant endedAt;
}
