package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.hibernate.annotations.CreationTimestamp;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "teams")
public class Team extends IdentityEntity {
    private String name;

    private String shortName;

    private String logoUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    private User manager;

    @ManyToMany
    @JoinTable(name = "team_players", joinColumns = @JoinColumn(name = "team_id"),
            inverseJoinColumns = @JoinColumn(name = "player_id"))
    private Set<Player> players = new HashSet<>();

    @CreationTimestamp
    @Setter(AccessLevel.NONE)
    private Instant createdAt;
}
