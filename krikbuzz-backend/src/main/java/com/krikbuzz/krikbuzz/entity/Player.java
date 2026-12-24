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
@Table(name = "players")
public class Player extends IdentityEntity {
    private String name;

    private String role;

    @CreationTimestamp
    @Setter(AccessLevel.NONE)
    private Instant createdAt;
}
