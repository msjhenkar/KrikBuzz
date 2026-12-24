package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "predictions")
public class Prediction extends IdentityEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(updatable = false)
    private Over over;

    @Column(updatable = false)
    private String bucket;

    private Short points;

    @CreationTimestamp
    @Setter(AccessLevel.NONE)
    private Instant createdAt;

    private Instant scoredAt;
}
