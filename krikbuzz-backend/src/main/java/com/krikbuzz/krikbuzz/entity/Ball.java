package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Generated;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@org.hibernate.annotations.SQLRestriction("id not in (select w.ball_id from withdrawn_balls w)")
@Table(name = "balls")
public class Ball extends IdentityEntity {
    @Generated
    @Setter(AccessLevel.NONE)
    private Long matchId;

    @Generated
    @Setter(AccessLevel.NONE)
    private long seq;

    @ManyToOne(fetch = FetchType.LAZY)
    private Over over;

    @Generated
    private int sequenceNumber;

    private boolean freeHitBefore;

    @ManyToOne(fetch = FetchType.LAZY)
    private Player striker;

    @ManyToOne(fetch = FetchType.LAZY)
    private Player nonStriker;

    @ManyToOne(fetch = FetchType.LAZY)
    private Player bowler;

    private int batRuns;

    private int wides;

    private int noBalls;

    private int byes;

    private int legByes;

    private int penaltyRuns;

    @ManyToOne(fetch = FetchType.LAZY)
    private Player dismissedPlayer;

    private String wicketType;

    @Generated
    @Setter(AccessLevel.NONE)
    private boolean isLegal;

    @Generated
    @Setter(AccessLevel.NONE)
    private int extraRuns;

    @Generated
    @Setter(AccessLevel.NONE)
    private long scoreAfter;

    @Generated
    @Setter(AccessLevel.NONE)
    private long wicketsAfter;

    @Generated
    @Setter(AccessLevel.NONE)
    private long legalBallsAfter;

    @CreationTimestamp
    @Setter(AccessLevel.NONE)
    private Instant createdAt;
}
