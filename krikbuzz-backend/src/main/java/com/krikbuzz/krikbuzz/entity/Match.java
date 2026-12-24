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
@Table(name = "matches")
public class Match extends IdentityEntity {
    private String publicId;

    @ManyToOne(fetch = FetchType.LAZY)
    private Tournament tournament;

    @ManyToOne(fetch = FetchType.LAZY)
    private Team homeTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    private Team awayTeam;

    private Instant startsAt;

    private String venue;

    private Integer oversPerInnings;

    private String format;

    private String status = "scheduled";

    @Setter(AccessLevel.NONE)
    private boolean isDemo;

    @Generated
    @Setter(AccessLevel.NONE)
    private long lastSeq;

    @CreationTimestamp
    @Setter(AccessLevel.NONE)
    private Instant createdAt;

    public void setIsDemo(boolean isDemo) {
        this.isDemo = isDemo;
    }
}
