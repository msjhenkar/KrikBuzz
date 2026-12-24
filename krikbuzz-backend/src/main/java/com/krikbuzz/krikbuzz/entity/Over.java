package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "overs")
public class Over extends IdentityEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    private Innings innings;

    private int overNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    private Player bowler;

    private String status = "UPCOMING";

    private String resultBucket;

    private Instant startedAt;

    private Instant completedAt;
}
