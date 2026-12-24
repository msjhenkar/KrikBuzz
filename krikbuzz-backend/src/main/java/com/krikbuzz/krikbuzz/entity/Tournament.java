package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tournaments")
public class Tournament extends IdentityEntity {
    private String name;

    private LocalDate startsOn;

    private LocalDate endsOn;
}
