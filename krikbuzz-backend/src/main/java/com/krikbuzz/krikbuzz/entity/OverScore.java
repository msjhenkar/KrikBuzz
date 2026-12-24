package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import lombok.Getter;

@Getter
@Entity
@Table(name = "over_scores")
@Immutable
public class OverScore {
    @Id
    private Long overId;

    private long runs;

    private long wickets;

    private long legalBalls;
}
